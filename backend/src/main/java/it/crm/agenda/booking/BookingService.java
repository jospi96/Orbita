package it.crm.agenda.booking;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.crm.agenda.AppointmentBooked;
import it.crm.agenda.AppointmentCancelled;
import it.crm.agenda.AppointmentRejected;
import it.crm.agenda.catalog.ServiceOffering;
import it.crm.agenda.catalog.ServiceOfferingRepository;
import it.crm.agenda.staff.AbsenceRepository;
import it.crm.agenda.staff.Operator;
import it.crm.agenda.staff.OperatorRepository;
import it.crm.agenda.staff.WorkShiftRepository;
import it.crm.customer.Customer;
import it.crm.customer.CustomerService;
import it.crm.tenant.Location;
import it.crm.tenant.LocationRepository;

@Service
public class BookingService {

    private static final Set<AppointmentStatus> ACTIVE = EnumSet.of(AppointmentStatus.CONFIRMED,
            AppointmentStatus.RECONFIRMED, AppointmentStatus.COMPLETED, AppointmentStatus.NO_SHOW);

    private final AppointmentRepository appointments;
    private final BookingRulesRepository rulesRepository;
    private final ServiceOfferingRepository services;
    private final OperatorRepository operators;
    private final WorkShiftRepository shifts;
    private final AbsenceRepository absences;
    private final LocationRepository locations;
    private final CustomerService customers;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    BookingService(AppointmentRepository appointments, BookingRulesRepository rulesRepository,
            ServiceOfferingRepository services, OperatorRepository operators, WorkShiftRepository shifts,
            AbsenceRepository absences, LocationRepository locations, CustomerService customers,
            ApplicationEventPublisher events, Clock clock) {
        this.appointments = appointments;
        this.rulesRepository = rulesRepository;
        this.services = services;
        this.operators = operators;
        this.shifts = shifts;
        this.absences = absences;
        this.locations = locations;
        this.customers = customers;
        this.events = events;
        this.clock = clock;
    }

    public record BookingRequest(UUID customerId, UUID locationId, UUID operatorId, Instant startsAt,
            List<UUID> serviceIds, BookingChannel channel, boolean force) {
    }

    @Transactional(readOnly = true)
    public BookingRules rules(UUID locationId) {
        return rulesRepository.findByLocationId(locationId)
                .or(rulesRepository::findByLocationIdIsNull)
                .orElseGet(BookingRules::new);
    }

    @Transactional(readOnly = true)
    public OperatorProposer.Proposal proposeOperators(UUID locationId, List<UUID> serviceIds) {
        Set<UUID> skills = requiredSkills(loadServices(serviceIds));
        return OperatorProposer.propose(operators.findByActiveTrueOrderByPriorityAsc(), locationId, skills,
                rules(locationId).getProposedOperators());
    }

    @Transactional(readOnly = true)
    public List<Instant> freeSlots(UUID locationId, UUID operatorId, LocalDate date, List<UUID> serviceIds,
            boolean online) {
        Location location = location(locationId);
        ZoneId zone = ZoneId.of(location.getTimeZone());
        BookingRules rules = rules(locationId);
        int duration = loadServices(serviceIds).stream().mapToInt(ServiceOffering::totalDurationMinutes).sum();

        List<SlotFinder.TimeWindow> opening = location.getOpeningHours().stream()
                .filter(h -> h.getDayOfWeek() == date.getDayOfWeek())
                .map(h -> new SlotFinder.TimeWindow(h.getOpensAt(), h.getClosesAt()))
                .toList();
        List<SlotFinder.TimeWindow> shiftWindows = shifts
                .findByOperatorIdAndLocationIdAndDayOfWeek(operatorId, locationId, date.getDayOfWeek()).stream()
                .map(s -> new SlotFinder.TimeWindow(s.getStartsAt(), s.getEndsAt()))
                .toList();

        Instant dayStart = date.atStartOfDay(zone).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant();
        List<SlotFinder.Busy> busy = new ArrayList<>(busyIntervals(operatorId, dayStart, dayEnd));

        Instant now = clock.instant();
        Instant earliest = online ? now.plus(Duration.ofMinutes(rules.getMinBookingNoticeMinutes())) : now;
        return SlotFinder.freeSlots(date, zone, SlotFinder.intersect(shiftWindows, opening), busy, duration,
                rules.getSlotGranularityMinutes(), earliest);
    }

    @Transactional
    public Appointment book(BookingRequest request) {
        Instant now = clock.instant();
        BookingRules rules = rules(request.locationId());
        List<ServiceOffering> chosen = loadServices(request.serviceIds());
        Operator operator = operators.findByIdForUpdate(request.operatorId())
                .orElseThrow(() -> new NoSuchElementException("Operatore non trovato"));
        boolean forced = request.force() && !request.channel().isOnline();

        if (request.channel().isOnline()) {
            Customer customer = customers.get(request.customerId());
            if (customer.isOnlineBookingBlocked()) {
                throw new IllegalStateException("Prenotazione online bloccata: contattare il salone");
            }
            if (chosen.stream().anyMatch(s -> !s.isBookableOnline())) {
                throw new IllegalStateException("Uno dei servizi non e' prenotabile online");
            }
        }
        if (!forced) {
            if (!operator.isActive() || !operator.worksAt(request.locationId())
                    || !operator.hasAllSkills(requiredSkills(chosen))) {
                throw new IllegalStateException("L'operatore non ha tutte le competenze richieste o non lavora nella sede");
            }
            if (request.channel().isOnline() && !operator.isBookableOnline()) {
                throw new IllegalStateException("L'operatore non e' prenotabile online");
            }
            LocalDate date = request.startsAt().atZone(ZoneId.of(location(request.locationId()).getTimeZone()))
                    .toLocalDate();
            if (!freeSlots(request.locationId(), operator.getId(), date, request.serviceIds(),
                    request.channel().isOnline()).contains(request.startsAt())) {
                throw new IllegalStateException("Orario non disponibile");
            }
        }

        List<AppointmentLine> lines = chosen.stream()
                .map(s -> new AppointmentLine(s.getId(), s.getName(), s.totalDurationMinutes(), s.getPrice()))
                .toList();
        Instant rejectableUntil = request.channel().isOnline()
                ? earliestOf(now.plus(Duration.ofMinutes(rules.getRejectionWindowMinutes())), request.startsAt())
                : null;
        Appointment appointment = appointments.saveAndFlush(new Appointment(request.customerId(), request.locationId(),
                operator.getId(), request.startsAt(), lines, request.channel(), rejectableUntil, forced));

        events.publishEvent(new AppointmentBooked(appointment.getTenantId(), appointment.getId(),
                appointment.getCustomerId(), appointment.getOperatorId(), appointment.getStartsAt(),
                appointment.getRejectableUntil(), appointment.getChannel().name(),
                rules.getReconfirmationDaysBefore()));
        return appointment;
    }

    @Transactional
    public Appointment reject(UUID appointmentId, String reason) {
        Appointment a = get(appointmentId);
        a.reject(reason, clock.instant());
        events.publishEvent(new AppointmentRejected(a.getTenantId(), a.getId(), a.getCustomerId(), a.getStartsAt(),
                reason));
        return a;
    }

    @Transactional
    public Appointment cancel(UUID appointmentId, boolean byCustomer) {
        Appointment a = get(appointmentId);
        if (byCustomer) {
            Instant limit = a.getStartsAt().minus(Duration.ofHours(rules(a.getLocationId()).getMinCancellationNoticeHours()));
            if (clock.instant().isAfter(limit)) {
                throw new IllegalStateException("Disdetta online non piu' possibile: contattare il salone");
            }
        }
        a.cancel();
        events.publishEvent(new AppointmentCancelled(a.getTenantId(), a.getId(), a.getCustomerId(),
                a.getLocationId(), a.getStartsAt(), a.getEndsAt(), byCustomer));
        return a;
    }

    @Transactional
    public Appointment reconfirm(UUID appointmentId) {
        Appointment a = get(appointmentId);
        a.reconfirm();
        return a;
    }

    @Transactional
    public Appointment markNoShow(UUID appointmentId) {
        Appointment a = get(appointmentId);
        a.markNoShow();
        customers.recordNoShow(a.getCustomerId(), rules(a.getLocationId()).getNoShowBlockThreshold());
        return a;
    }

    @Transactional(readOnly = true)
    public Appointment get(UUID id) {
        return appointments.findById(id).orElseThrow(() -> new NoSuchElementException("Appuntamento non trovato: " + id));
    }

    private List<SlotFinder.Busy> busyIntervals(UUID operatorId, Instant from, Instant to) {
        List<SlotFinder.Busy> busy = new ArrayList<>();
        appointments.findByOperatorIdAndStatusInAndStartsAtBeforeAndEndsAtAfter(operatorId, ACTIVE, to, from)
                .forEach(a -> busy.add(new SlotFinder.Busy(a.getStartsAt(), a.getEndsAt())));
        absences.findByOperatorIdAndApprovedTrueAndStartsAtBeforeAndEndsAtAfter(operatorId, to, from)
                .forEach(a -> busy.add(new SlotFinder.Busy(a.getStartsAt(), a.getEndsAt())));
        busy.sort(Comparator.comparing(SlotFinder.Busy::start));
        return busy;
    }

    private List<ServiceOffering> loadServices(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException("Selezionare almeno un servizio");
        }
        List<ServiceOffering> found = services.findAllById(ids);
        if (found.size() != new HashSet<>(ids).size()) {
            throw new NoSuchElementException("Servizio non trovato");
        }
        return found.stream().sorted(Comparator.comparingInt(s -> ids.indexOf(s.getId()))).toList();
    }

    private static Set<UUID> requiredSkills(List<ServiceOffering> chosen) {
        Set<UUID> skills = new HashSet<>();
        chosen.forEach(s -> skills.addAll(s.getRequiredSkillIds()));
        return skills;
    }

    private Location location(UUID id) {
        return locations.findById(id).orElseThrow(() -> new NoSuchElementException("Sede non trovata: " + id));
    }

    private static Instant earliestOf(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }
}
