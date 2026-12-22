package it.orbita.agenda.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.agenda.dao.AppointmentRepository;
import it.orbita.agenda.dao.OperatorRepository;
import it.orbita.agenda.dto.MyAppointmentResponse;
import it.orbita.agenda.entity.Appointment;
import it.orbita.agenda.entity.AppointmentLine;
import it.orbita.agenda.entity.Operator;
import it.orbita.agenda.service.BookingRulesService;
import it.orbita.agenda.service.BookingService;
import it.orbita.agenda.service.CustomerAppointmentService;
import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.customer.service.CustomerService;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.service.LocationService;

@Service
@Transactional(readOnly = true)
class CustomerAppointmentServiceImpl implements CustomerAppointmentService {

    private static final int MAX_APPOINTMENTS = 100;

    private final AppointmentRepository appointments;
    private final OperatorRepository operators;
    private final BookingRulesService rules;
    private final BookingService booking;
    private final LocationService locations;
    private final CustomerService customers;
    private final CustomerAccountService accounts;
    private final Clock clock;

    CustomerAppointmentServiceImpl(
            AppointmentRepository appointments,
            OperatorRepository operators,
            BookingRulesService rules,
            BookingService booking,
            LocationService locations,
            CustomerService customers,
            CustomerAccountService accounts,
            Clock clock) {
        this.appointments = appointments;
        this.operators = operators;
        this.rules = rules;
        this.booking = booking;
        this.locations = locations;
        this.customers = customers;
        this.accounts = accounts;
        this.clock = clock;
    }

    @Override
    public List<MyAppointmentResponse> mine(@Nullable String session) {
        CustomerIdentity account = accounts.require(session);
        return appointments.ofAccount(account.id(), customerIds(account), Limit.of(MAX_APPOINTMENTS)).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public MyAppointmentResponse cancel(@Nullable String session, UUID appointmentId) {
        Appointment appointment = own(accounts.require(session), appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appuntamento", appointmentId));
        booking.cancel(appointment.getId(), true);
        return toResponse(appointment);
    }

    /** L'appuntamento, solo se e' del cliente. */
    Optional<Appointment> own(CustomerIdentity account, UUID appointmentId) {
        return appointments
                .findById(appointmentId)
                .filter(found -> account.id().equals(found.getAccountId())
                        || customerIds(account).contains(found.getCustomerId()));
    }

    private Set<UUID> customerIds(CustomerIdentity account) {
        String email = account.verifiedEmail();
        return email == null ? Set.of() : customers.idsByEmail(email);
    }

    private MyAppointmentResponse toResponse(Appointment appointment) {
        LocationResponse location = locations.get(appointment.getLocationId());
        Instant deadline = appointment
                .getStartsAt()
                .minus(Duration.ofHours(
                        rules.forLocation(appointment.getLocationId()).getMinCancellationNoticeHours()));
        boolean cancellable =
                appointment.getStatus().isActive() && clock.instant().isBefore(deadline);
        return new MyAppointmentResponse(
                appointment.getId(),
                appointment.getStartsAt(),
                appointment.getEndsAt(),
                appointment.getStatus(),
                location.name(),
                location.timeZone(),
                operators
                        .findById(appointment.getOperatorId())
                        .map(Operator::getDisplayName)
                        .orElse(""),
                appointment.getLines().stream()
                        .map(AppointmentLine::getServiceName)
                        .toList(),
                cancellable ? deadline : null);
    }
}
