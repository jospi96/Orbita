package it.orbita.agenda.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.agenda.dao.AbsenceRepository;
import it.orbita.agenda.dao.AppointmentRepository;
import it.orbita.agenda.dao.OperatorRepository;
import it.orbita.agenda.dao.ServiceOfferingRepository;
import it.orbita.agenda.dao.WorkShiftRepository;
import it.orbita.agenda.dto.AgendaEntryResponse;
import it.orbita.agenda.dto.AppointmentResponse;
import it.orbita.agenda.dto.BookAppointmentRequest;
import it.orbita.agenda.dto.OperatorProposalResponse;
import it.orbita.agenda.dto.RescheduleAppointmentRequest;
import it.orbita.agenda.entity.Appointment;
import it.orbita.agenda.entity.AppointmentLine;
import it.orbita.agenda.entity.BookingRules;
import it.orbita.agenda.entity.Operator;
import it.orbita.agenda.entity.ServiceOffering;
import it.orbita.agenda.event.AppointmentBooked;
import it.orbita.agenda.event.AppointmentCancelled;
import it.orbita.agenda.event.AppointmentRejected;
import it.orbita.agenda.event.AppointmentRescheduled;
import it.orbita.agenda.exception.AgendaErrorCode;
import it.orbita.agenda.mapper.AppointmentMapper;
import it.orbita.agenda.mapper.StaffMapper;
import it.orbita.agenda.model.AppointmentStatus;
import it.orbita.agenda.service.BookingRulesService;
import it.orbita.agenda.service.BookingService;
import it.orbita.agenda.service.scheduling.OperatorProposer;
import it.orbita.agenda.service.scheduling.SlotFinder;
import it.orbita.agenda.service.scheduling.SlotFinder.Busy;
import it.orbita.agenda.service.scheduling.SlotFinder.SlotQuery;
import it.orbita.agenda.service.scheduling.SlotFinder.TimeWindow;
import it.orbita.customer.dto.CustomerContact;
import it.orbita.customer.service.CustomerService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.CommonErrorCode;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.TimeUtils;
import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.service.LocationService;

/** Prenotazioni: orari liberi, inserimento, spostamento, stati dell'appuntamento e agenda dello staff. */
@Service
@Transactional(readOnly = true)
class BookingServiceImpl implements BookingService {

    private static final Set<AppointmentStatus> OCCUPYING = Arrays.stream(AppointmentStatus.values())
            .filter(AppointmentStatus::occupiesSlot)
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(AppointmentStatus.class)));

    /** In agenda restano visibili anche i completati e i no-show, non i rifiutati e i disdetti. */
    private static final Set<AppointmentStatus> VISIBLE_IN_AGENDA = OCCUPYING;

    private final AppointmentRepository appointments;
    private final BookingRulesService bookingRules;
    private final ServiceOfferingRepository services;
    private final OperatorRepository operators;
    private final WorkShiftRepository shifts;
    private final AbsenceRepository absences;
    private final LocationService locations;
    private final CustomerService customers;
    private final AppointmentMapper appointmentMapper;
    private final StaffMapper staffMapper;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    BookingServiceImpl(
            AppointmentRepository appointments,
            BookingRulesService bookingRules,
            ServiceOfferingRepository services,
            OperatorRepository operators,
            WorkShiftRepository shifts,
            AbsenceRepository absences,
            LocationService locations,
            CustomerService customers,
            AppointmentMapper appointmentMapper,
            StaffMapper staffMapper,
            ApplicationEventPublisher events,
            Clock clock) {
        this.appointments = appointments;
        this.bookingRules = bookingRules;
        this.services = services;
        this.operators = operators;
        this.shifts = shifts;
        this.absences = absences;
        this.locations = locations;
        this.customers = customers;
        this.appointmentMapper = appointmentMapper;
        this.staffMapper = staffMapper;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public OperatorProposalResponse proposeOperators(UUID locationId, List<UUID> serviceIds) {
        Set<UUID> skills = requiredSkills(loadServices(serviceIds));
        OperatorProposer.Proposal proposal = OperatorProposer.propose(
                operators.findByActiveTrueOrderByPriorityAscDisplayNameAsc(),
                locationId,
                skills,
                rules(locationId).getProposedOperators());
        return new OperatorProposalResponse(
                staffMapper.toOptions(proposal.proposed()), staffMapper.toOptions(proposal.others()));
    }

    @Override
    public List<Instant> freeSlots(
            UUID locationId, UUID operatorId, LocalDate date, List<UUID> serviceIds, boolean online) {
        return computeFreeSlots(
                locations.get(locationId), operatorId, date, lines(loadServices(serviceIds)), online, null);
    }

    @Override
    @Transactional
    public AppointmentResponse book(BookAppointmentRequest request) {
        return create(request, null);
    }

    @Override
    @Transactional
    public AppointmentResponse book(BookAppointmentRequest request, UUID accountId) {
        return create(request, accountId);
    }

    private AppointmentResponse create(BookAppointmentRequest request, @Nullable UUID accountId) {
        Instant now = clock.instant();
        LocationResponse location = locations.get(request.locationId());
        BookingRules rules = rules(request.locationId());
        List<ServiceOffering> chosen = loadServices(request.serviceIds());
        Operator operator = operators
                .findByIdForUpdate(request.operatorId())
                .orElseThrow(() -> new ResourceNotFoundException("Operatore", request.operatorId()));
        boolean online = request.channel().isOnline();
        boolean forced = request.force() && !online;

        if (online) {
            checkOnlineBookingAllowed(request.customerId(), chosen, operator);
        }
        if (!forced) {
            checkOperatorEligible(operator, request.locationId(), chosen);
            LocalDate date = request.startsAt().atZone(location.zone()).toLocalDate();
            if (!computeFreeSlots(location, operator.getId(), date, lines(chosen), online, null)
                    .contains(request.startsAt())) {
                throw new BusinessRuleException(AgendaErrorCode.SLOT_NOT_AVAILABLE, "Orario non disponibile");
            }
        }

        Instant rejectableUntil = online
                ? TimeUtils.earliest(
                        now.plus(Duration.ofMinutes(rules.getRejectionWindowMinutes())), request.startsAt())
                : null;
        Appointment created = new Appointment(
                request.customerId(),
                request.locationId(),
                operator.getId(),
                request.startsAt(),
                lines(chosen),
                request.channel(),
                rejectableUntil,
                forced);
        created.bookedWith(accountId);
        Appointment appointment = appointments.saveAndFlush(created);

        events.publishEvent(new AppointmentBooked(
                appointment.getTenantId(),
                appointment.getId(),
                appointment.getCustomerId(),
                appointment.getLocationId(),
                appointment.getOperatorId(),
                appointment.getStartsAt(),
                appointment.getRejectableUntil(),
                appointment.getChannel().name(),
                rules.getReconfirmationDaysBefore(),
                location.timeZone()));
        return appointmentMapper.toResponse(appointment);
    }

    @Override
    public AppointmentResponse get(UUID appointmentId) {
        return appointmentMapper.toResponse(find(appointmentId));
    }

    @Override
    public List<AgendaEntryResponse> agenda(
            UUID locationId, Instant from, Instant to, @Nullable UUID operatorId, @Nullable UUID ownUserId) {
        Set<UUID> allowedOperators = ownUserId == null
                ? null
                : operators.findByUserId(ownUserId).stream()
                        .map(Operator::getId)
                        .collect(Collectors.toSet());
        List<Appointment> found = appointments
                .findByLocationIdAndStatusInAndStartsAtBeforeAndEndsAtAfterOrderByStartsAtAsc(
                        locationId, VISIBLE_IN_AGENDA, to, from)
                .stream()
                .filter(appointment ->
                        operatorId == null || appointment.getOperatorId().equals(operatorId))
                .filter(appointment ->
                        allowedOperators == null || allowedOperators.contains(appointment.getOperatorId()))
                .toList();
        Map<UUID, CustomerContact> byId =
                customers
                        .getContacts(
                                found.stream().map(Appointment::getCustomerId).collect(Collectors.toSet()))
                        .stream()
                        .collect(Collectors.toMap(CustomerContact::id, Function.identity()));
        return found.stream()
                .map(appointment -> {
                    CustomerContact customer = byId.get(appointment.getCustomerId());
                    return new AgendaEntryResponse(
                            appointment.getId(),
                            appointment.getLocationId(),
                            appointment.getOperatorId(),
                            appointment.getCustomerId(),
                            customer == null ? "Cliente" : customer.firstName() + " " + customer.lastName(),
                            customer == null ? null : customer.phone(),
                            customer != null && customer.onlineBookingBlocked(),
                            appointment.getStartsAt(),
                            appointment.getEndsAt(),
                            appointment.getStatus(),
                            appointment.getChannel(),
                            appointment.getRejectableUntil(),
                            appointment.isForced(),
                            appointment.getLines().stream()
                                    .map(appointmentMapper::toResponse)
                                    .toList());
                })
                .toList();
    }

    @Override
    public void requireOwnAppointment(UUID appointmentId, UUID userId) {
        requireOwnOperator(find(appointmentId).getOperatorId(), userId);
    }

    @Override
    public void requireOwnOperator(UUID operatorId, UUID userId) {
        if (operators.findByUserId(userId).stream()
                .noneMatch(operator -> operator.getId().equals(operatorId))) {
            throw new OrbitaException(
                    CommonErrorCode.ACCESS_DENIED, "Puoi lavorare solo sugli appuntamenti della tua agenda");
        }
    }

    @Override
    @Transactional
    public AppointmentResponse reschedule(UUID appointmentId, RescheduleAppointmentRequest request) {
        Appointment appointment = find(appointmentId);
        LocationResponse location = locations.get(appointment.getLocationId());
        Operator operator = operators
                .findByIdForUpdate(request.operatorId())
                .orElseThrow(() -> new ResourceNotFoundException("Operatore", request.operatorId()));
        if (!request.force()) {
            List<ServiceOffering> chosen = loadServices(appointment.getLines().stream()
                    .map(AppointmentLine::getServiceId)
                    .toList());
            checkOperatorEligible(operator, appointment.getLocationId(), chosen);
            LocalDate date = request.startsAt().atZone(location.zone()).toLocalDate();
            if (!computeFreeSlots(location, operator.getId(), date, appointment.getLines(), false, appointment.getId())
                    .contains(request.startsAt())) {
                throw new BusinessRuleException(AgendaErrorCode.SLOT_NOT_AVAILABLE, "Orario non disponibile");
            }
        }
        Instant previousStart = appointment.getStartsAt();
        appointment.reschedule(operator.getId(), request.startsAt(), request.force());
        appointments.flush();
        if (!previousStart.equals(appointment.getStartsAt())) {
            events.publishEvent(new AppointmentRescheduled(
                    appointment.getTenantId(),
                    appointment.getId(),
                    appointment.getCustomerId(),
                    appointment.getLocationId(),
                    previousStart,
                    appointment.getStartsAt(),
                    rules(appointment.getLocationId()).getReconfirmationDaysBefore(),
                    location.timeZone()));
        }
        return appointmentMapper.toResponse(appointment);
    }

    @Override
    @Transactional
    public AppointmentResponse reject(UUID appointmentId, String reason) {
        Appointment appointment = find(appointmentId);
        appointment.reject(reason, clock.instant());
        events.publishEvent(new AppointmentRejected(
                appointment.getTenantId(),
                appointment.getId(),
                appointment.getCustomerId(),
                appointment.getStartsAt(),
                reason));
        return appointmentMapper.toResponse(appointment);
    }

    @Override
    @Transactional
    public AppointmentResponse cancel(UUID appointmentId, boolean byCustomer) {
        Appointment appointment = find(appointmentId);
        if (byCustomer) {
            Duration notice =
                    Duration.ofHours(rules(appointment.getLocationId()).getMinCancellationNoticeHours());
            if (clock.instant().isAfter(appointment.getStartsAt().minus(notice))) {
                throw new BusinessRuleException(
                        AgendaErrorCode.CANCELLATION_TOO_LATE,
                        "Disdetta online non piu' possibile: contattare il salone");
            }
        }
        appointment.cancel();
        events.publishEvent(new AppointmentCancelled(
                appointment.getTenantId(),
                appointment.getId(),
                appointment.getCustomerId(),
                appointment.getLocationId(),
                appointment.getStartsAt(),
                appointment.getEndsAt(),
                byCustomer));
        return appointmentMapper.toResponse(appointment);
    }

    @Override
    @Transactional
    public AppointmentResponse reconfirm(UUID appointmentId) {
        Appointment appointment = find(appointmentId);
        appointment.reconfirm();
        return appointmentMapper.toResponse(appointment);
    }

    @Override
    @Transactional
    public AppointmentResponse markNoShow(UUID appointmentId) {
        Appointment appointment = find(appointmentId);
        appointment.markNoShow(clock.instant());
        customers.recordNoShow(
                appointment.getCustomerId(), rules(appointment.getLocationId()).getNoShowBlockThreshold());
        return appointmentMapper.toResponse(appointment);
    }

    private void checkOnlineBookingAllowed(UUID customerId, List<ServiceOffering> chosen, Operator operator) {
        if (customers.get(customerId).onlineBookingBlocked()) {
            throw new BusinessRuleException(
                    AgendaErrorCode.ONLINE_BOOKING_BLOCKED, "Prenotazione online bloccata: contattare il salone");
        }
        if (chosen.stream().anyMatch(service -> !service.isBookableOnline())) {
            throw new BusinessRuleException(
                    AgendaErrorCode.SERVICE_NOT_BOOKABLE_ONLINE, "Uno dei servizi non e' prenotabile online");
        }
        if (!operator.isBookableOnline()) {
            throw new BusinessRuleException(
                    AgendaErrorCode.OPERATOR_NOT_BOOKABLE_ONLINE, "L'operatore non e' prenotabile online");
        }
    }

    private static void checkOperatorEligible(Operator operator, UUID locationId, List<ServiceOffering> chosen) {
        if (!operator.canServe(locationId, requiredSkills(chosen))) {
            throw new BusinessRuleException(
                    AgendaErrorCode.OPERATOR_NOT_ELIGIBLE,
                    "L'operatore non ha tutte le competenze richieste o non lavora nella sede");
        }
    }

    private List<Instant> computeFreeSlots(
            LocationResponse location,
            UUID operatorId,
            LocalDate date,
            List<AppointmentLine> lines,
            boolean online,
            @Nullable UUID ignoredAppointmentId) {
        ZoneId zone = location.zone();
        BookingRules rules = rules(location.id());
        List<TimeWindow> opening = location.openingHours().stream()
                .filter(hours -> location.active() && hours.dayOfWeek() == date.getDayOfWeek())
                .map(hours -> new TimeWindow(hours.opensAt(), hours.closesAt()))
                .toList();
        List<TimeWindow> shiftWindows =
                shifts
                        .findByOperatorIdAndLocationIdAndDayOfWeek(operatorId, location.id(), date.getDayOfWeek())
                        .stream()
                        .map(shift -> new TimeWindow(shift.getStartsAt(), shift.getEndsAt()))
                        .toList();
        Instant now = clock.instant();
        Instant earliest = online ? now.plus(Duration.ofMinutes(rules.getMinBookingNoticeMinutes())) : now;
        return SlotFinder.freeSlots(new SlotQuery(
                date,
                zone,
                SlotFinder.intersect(shiftWindows, opening),
                busyIntervals(
                        operatorId,
                        TimeUtils.startOfDay(date, zone),
                        TimeUtils.endOfDay(date, zone),
                        ignoredAppointmentId),
                AppointmentLine.workSpans(lines),
                lines.stream().mapToInt(AppointmentLine::getDurationMinutes).sum(),
                rules.getSlotGranularityMinutes(),
                earliest));
    }

    private List<Busy> busyIntervals(UUID operatorId, Instant from, Instant to, @Nullable UUID ignoredAppointmentId) {
        List<Busy> busy = new ArrayList<>();
        appointments
                .findByOperatorIdAndStatusInAndStartsAtBeforeAndEndsAtAfter(operatorId, OCCUPYING, to, from)
                .stream()
                .filter(appointment ->
                        ignoredAppointmentId == null || !ignoredAppointmentId.equals(appointment.getId()))
                .forEach(appointment -> appointment
                        .workSpans()
                        .forEach(span -> busy.add(new Busy(
                                appointment.getStartsAt().plus(Duration.ofMinutes(span.from())),
                                appointment.getStartsAt().plus(Duration.ofMinutes(span.to()))))));
        absences.findByOperatorIdAndApprovedTrueAndStartsAtBeforeAndEndsAtAfter(operatorId, to, from)
                .forEach(absence -> busy.add(new Busy(absence.getStartsAt(), absence.getEndsAt())));
        busy.sort(Comparator.comparing(Busy::start));
        return busy;
    }

    private BookingRules rules(UUID locationId) {
        return bookingRules.forLocation(locationId);
    }

    /** Servizi nell'ordine scelto dal cliente; fallisce se uno non esiste. */
    private List<ServiceOffering> loadServices(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessRuleException(AgendaErrorCode.NO_SERVICE_SELECTED, "Selezionare almeno un servizio");
        }
        Set<UUID> unique = new LinkedHashSet<>(ids);
        Map<UUID, ServiceOffering> found = services.findAllById(unique).stream()
                .collect(Collectors.toMap(ServiceOffering::getId, Function.identity()));
        return unique.stream()
                .map(id -> {
                    ServiceOffering service = found.get(id);
                    if (service == null) {
                        throw new ResourceNotFoundException("Servizio", id);
                    }
                    return service;
                })
                .toList();
    }

    private static List<AppointmentLine> lines(List<ServiceOffering> chosen) {
        return chosen.stream().map(AppointmentLine::of).toList();
    }

    private static Set<UUID> requiredSkills(List<ServiceOffering> chosen) {
        Set<UUID> skills = new HashSet<>();
        chosen.forEach(service -> skills.addAll(service.getRequiredSkillIds()));
        return skills;
    }

    private Appointment find(UUID appointmentId) {
        return appointments
                .findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appuntamento", appointmentId));
    }
}
