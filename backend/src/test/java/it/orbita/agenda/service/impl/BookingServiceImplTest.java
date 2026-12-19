package it.orbita.agenda.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import it.orbita.agenda.dao.AbsenceRepository;
import it.orbita.agenda.dao.AppointmentRepository;
import it.orbita.agenda.dao.BookingRulesRepository;
import it.orbita.agenda.dao.OperatorRepository;
import it.orbita.agenda.dao.ServiceOfferingRepository;
import it.orbita.agenda.dao.WorkShiftRepository;
import it.orbita.agenda.dto.BookAppointmentRequest;
import it.orbita.agenda.entity.Appointment;
import it.orbita.agenda.entity.AppointmentLine;
import it.orbita.agenda.entity.Operator;
import it.orbita.agenda.entity.ServiceOffering;
import it.orbita.agenda.entity.ServicePhase;
import it.orbita.agenda.entity.WorkShift;
import it.orbita.agenda.event.AppointmentBooked;
import it.orbita.agenda.exception.AgendaErrorCode;
import it.orbita.agenda.mapper.AppointmentMapper;
import it.orbita.agenda.mapper.StaffMapper;
import it.orbita.agenda.model.BookingChannel;
import it.orbita.customer.dto.CustomerResponse;
import it.orbita.customer.service.CustomerService;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.support.TestEntities;
import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.dto.OpeningHoursDto;
import it.orbita.tenant.service.LocationService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceImplTest {

    /** Lunedi' 11 gennaio 2027, 08:00 ora di Roma. */
    private static final Instant NOW = Instant.parse("2027-01-11T07:00:00Z");
    /** Martedi' 12 gennaio 2027, 10:00 ora di Roma. */
    private static final Instant TUESDAY_10 = Instant.parse("2027-01-12T09:00:00Z");

    @Mock
    AppointmentRepository appointments;

    @Mock
    BookingRulesRepository rules;

    @Mock
    ServiceOfferingRepository services;

    @Mock
    OperatorRepository operators;

    @Mock
    WorkShiftRepository shifts;

    @Mock
    AbsenceRepository absences;

    @Mock
    LocationService locations;

    @Mock
    CustomerService customers;

    @Mock
    ApplicationEventPublisher events;

    private BookingServiceImpl booking;

    private final UUID locationId = UUID.randomUUID();
    private final UUID customerId = UUID.randomUUID();
    private final UUID cutSkill = UUID.randomUUID();
    private ServiceOffering cut;
    private Operator anna;

    @BeforeEach
    void setUp() {
        booking = new BookingServiceImpl(
                appointments,
                rules,
                services,
                operators,
                shifts,
                absences,
                locations,
                customers,
                Mappers.getMapper(AppointmentMapper.class),
                Mappers.getMapper(StaffMapper.class),
                events,
                Clock.fixed(NOW, ZoneOffset.UTC));

        cut = TestEntities.withRandomId(new ServiceOffering(
                "Taglio",
                null,
                new BigDecimal("30.00"),
                List.of(new ServicePhase("Taglio", 45, true)),
                Set.of(cutSkill)));
        anna = TestEntities.withRandomId(new Operator("Anna", 1, Set.of(locationId)));
        anna.addSkills(Set.of(cutSkill));

        lenient()
                .when(locations.get(locationId))
                .thenReturn(new LocationResponse(
                        locationId,
                        "Centro",
                        null,
                        "Europe/Rome",
                        List.of(new OpeningHoursDto(DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(19, 0)))));
        lenient().when(rules.findByLocationId(locationId)).thenReturn(Optional.empty());
        lenient().when(rules.findByLocationIdIsNull()).thenReturn(Optional.empty());
        lenient().when(services.findAllById(Set.of(cut.getId()))).thenReturn(List.of(cut));
        lenient().when(operators.findByIdForUpdate(anna.getId())).thenReturn(Optional.of(anna));
        lenient()
                .when(shifts.findByOperatorIdAndLocationIdAndDayOfWeek(anna.getId(), locationId, DayOfWeek.TUESDAY))
                .thenReturn(List.of(new WorkShift(
                        anna.getId(), locationId, DayOfWeek.TUESDAY, LocalTime.of(10, 0), LocalTime.of(13, 0))));
        lenient()
                .when(customers.get(customerId))
                .thenReturn(new CustomerResponse(customerId, "Giulia", "Rossi", false, false));
        lenient().when(appointments.saveAndFlush(any(Appointment.class))).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void onlineBookingIsConfirmedAndRejectableWithinTheWindow() {
        var response = booking.book(online(TUESDAY_10));

        assertThat(response.endsAt()).isEqualTo(TUESDAY_10.plusSeconds(45 * 60));
        assertThat(response.rejectableUntil()).isEqualTo(NOW.plusSeconds(120 * 60));
        var event = ArgumentCaptor.forClass(AppointmentBooked.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().timeZone()).isEqualTo("Europe/Rome");
        assertThat(event.getValue().reconfirmationDaysBefore()).isEqualTo(2);
    }

    @Test
    void blockedCustomerCannotBookOnline() {
        when(customers.get(customerId)).thenReturn(new CustomerResponse(customerId, "Giulia", "Rossi", false, true));

        assertErrorCode(() -> booking.book(online(TUESDAY_10)), AgendaErrorCode.ONLINE_BOOKING_BLOCKED);
        verify(appointments, never()).saveAndFlush(any());
    }

    @Test
    void operatorWithoutTheRequiredSkillsIsRejected() {
        anna.replaceSkills(Set.of());

        assertErrorCode(() -> booking.book(online(TUESDAY_10)), AgendaErrorCode.OPERATOR_NOT_ELIGIBLE);
    }

    @Test
    void slotOutsideTheShiftIsNotAvailable() {
        assertErrorCode(
                () -> booking.book(online(TUESDAY_10.plusSeconds(4 * 3600))), AgendaErrorCode.SLOT_NOT_AVAILABLE);
    }

    @Test
    void slotTakenByAnotherAppointmentIsNotAvailable() {
        var existing = new Appointment(
                customerId,
                locationId,
                anna.getId(),
                TUESDAY_10,
                List.of(AppointmentLine.of(cut)),
                BookingChannel.STAFF,
                null,
                false);
        when(appointments.findByOperatorIdAndStatusInAndStartsAtBeforeAndEndsAtAfter(
                        eq(anna.getId()), anyCollection(), any(), any()))
                .thenReturn(List.of(existing));

        assertErrorCode(() -> booking.book(online(TUESDAY_10)), AgendaErrorCode.SLOT_NOT_AVAILABLE);
    }

    @Test
    void staffCanForceABookingOutsideTheRules() {
        anna.replaceSkills(Set.of());
        var request = new BookAppointmentRequest(
                customerId,
                locationId,
                anna.getId(),
                TUESDAY_10.plusSeconds(8 * 3600),
                List.of(cut.getId()),
                BookingChannel.STAFF,
                true);

        var response = booking.book(request);

        assertThat(response.forced()).isTrue();
        assertThat(response.rejectableUntil()).isNull();
    }

    @Test
    void forceIsIgnoredForOnlineChannels() {
        anna.replaceSkills(Set.of());
        var request = new BookAppointmentRequest(
                customerId, locationId, anna.getId(), TUESDAY_10, List.of(cut.getId()), BookingChannel.WEB, true);

        assertErrorCode(() -> booking.book(request), AgendaErrorCode.OPERATOR_NOT_ELIGIBLE);
    }

    @Test
    void customerCannotCancelOnlineTheDayBefore() {
        var tomorrowMorning = new Appointment(
                customerId,
                locationId,
                anna.getId(),
                NOW.plusSeconds(20 * 3600),
                List.of(AppointmentLine.of(cut)),
                BookingChannel.WEB,
                null,
                false);
        var id = UUID.randomUUID();
        when(appointments.findById(id)).thenReturn(Optional.of(tomorrowMorning));

        assertErrorCode(() -> booking.cancel(id, true), AgendaErrorCode.CANCELLATION_TOO_LATE);
    }

    @Test
    void atLeastOneServiceMustBeSelected() {
        assertErrorCode(() -> booking.proposeOperators(locationId, List.of()), AgendaErrorCode.NO_SERVICE_SELECTED);
    }

    @Test
    void unknownServiceIsReportedAsNotFound() {
        var unknown = UUID.randomUUID();
        when(services.findAllById(Set.of(unknown))).thenReturn(List.of());

        assertThatThrownBy(() -> booking.proposeOperators(locationId, List.of(unknown)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private BookAppointmentRequest online(Instant startsAt) {
        return new BookAppointmentRequest(
                customerId, locationId, anna.getId(), startsAt, List.of(cut.getId()), BookingChannel.WEB, false);
    }

    private static void assertErrorCode(Runnable action, AgendaErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(OrbitaException.class)
                .extracting(ex -> ((OrbitaException) ex).getErrorCode())
                .isEqualTo(expected);
    }
}
