package it.orbita.agenda;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

import it.orbita.agenda.dto.BookAppointmentRequest;
import it.orbita.agenda.dto.CategoryRequest;
import it.orbita.agenda.dto.CreateOperatorRequest;
import it.orbita.agenda.dto.CreateServiceRequest;
import it.orbita.agenda.dto.OperatorOption;
import it.orbita.agenda.dto.RescheduleAppointmentRequest;
import it.orbita.agenda.dto.ServicePhaseDto;
import it.orbita.agenda.dto.ServiceResponse;
import it.orbita.agenda.dto.SkillRequest;
import it.orbita.agenda.dto.WorkShiftRequest;
import it.orbita.agenda.exception.AgendaErrorCode;
import it.orbita.agenda.model.AppointmentStatus;
import it.orbita.agenda.model.BookingChannel;
import it.orbita.agenda.service.BookingService;
import it.orbita.agenda.service.CatalogService;
import it.orbita.agenda.service.StaffService;
import it.orbita.customer.dto.IdentifyCustomerRequest;
import it.orbita.customer.service.CustomerService;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.CreateLocationRequest;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.dto.OpeningHoursDto;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.LocationService;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Flusso completo su H2 attraverso i service: template, proposta, slot, prenotazione, rifiuto, no-show. */
@SpringBootTest
@ActiveProfiles("test")
@Import(BookingFlowIntegrationTest.FixedClock.class)
class BookingFlowIntegrationTest {

    /** Lunedi' 11 gennaio 2027, 08:00 ora di Roma. */
    static final Instant NOW = Instant.parse("2027-01-11T07:00:00Z");

    static final LocalDate TUESDAY = LocalDate.of(2027, 1, 12);

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    TenantService tenants;

    @Autowired
    LocationService locations;

    @Autowired
    CatalogService catalog;

    @Autowired
    StaffService staff;

    @Autowired
    CustomerService customers;

    @Autowired
    BookingService booking;

    UUID tenantId;
    UUID location;
    UUID anna;
    UUID giulia;
    List<UUID> cutAndColor;

    @BeforeEach
    void setUp() {
        tenantId = tenants.create(new CreateTenantRequest("Salone Test", Sector.HAIRDRESSER, Set.of(ModuleCode.AGENDA)))
                .id();
        TenantContext.set(tenantId);

        location = locations
                .create(new CreateLocationRequest(
                        "Centro",
                        "Via Roma 1",
                        List.of(new OpeningHoursDto(DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(19, 0)))))
                .id();
        var women = catalog.createCategory(new CategoryRequest("Donna test", 9)).id();
        var cut = catalog.createSkill(new SkillRequest("Taglio test", women)).id();
        var color = catalog.createSkill(new SkillRequest("Colore test", women)).id();
        var cutService = catalog.createService(new CreateServiceRequest(
                "Taglio donna test",
                women,
                new BigDecimal("30.00"),
                List.of(new ServicePhaseDto("Taglio", 45, true)),
                Set.of(cut)));
        var colorService = catalog.createService(new CreateServiceRequest(
                "Colore test",
                women,
                new BigDecimal("50.00"),
                List.of(new ServicePhaseDto("Applicazione", 30, true), new ServicePhaseDto("Posa", 30, false)),
                Set.of(color)));
        cutAndColor = List.of(cutService.id(), colorService.id());

        anna = staff.createOperator(new CreateOperatorRequest("Anna", 1, Set.of(location), Set.of(cut, color)))
                .id();
        staff.createOperator(new CreateOperatorRequest("Bruno", 2, Set.of(location), Set.of(cut)));
        staff.addWeeklyShift(
                anna, new WorkShiftRequest(location, DayOfWeek.TUESDAY, LocalTime.of(10, 0), LocalTime.of(13, 0)));

        giulia = customers
                .identify(new IdentifyCustomerRequest(
                        "Giulia", "Rossi", "333 1234567", "giulia@example.com", true, false))
                .id();
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    void sectorTemplateIsLoadedIntoTheNewTenantOnly() {
        assertThat(catalog.listServices()).extracting(ServiceResponse::name).contains("Piega", "Barba");

        TenantContext.set(UUID.randomUUID());
        assertThat(catalog.listServices()).isEmpty();
    }

    @Test
    void onlineBookingIsConfirmedButRejectable() {
        var proposal = booking.proposeOperators(location, cutAndColor);
        assertThat(proposal.proposed()).extracting(OperatorOption::displayName).containsExactly("Anna");

        // Taglio 45 + Colore 60 = 105 minuti nella finestra 10:00-13:00 => 10:00 ... 11:15
        var slots = booking.freeSlots(location, anna, TUESDAY, cutAndColor, true);
        assertThat(slots).hasSize(6).first().isEqualTo(Instant.parse("2027-01-12T09:00:00Z"));

        var request = new BookAppointmentRequest(
                giulia, location, anna, slots.getFirst(), cutAndColor, BookingChannel.WEB, false);
        var appointment = booking.book(request);

        assertThat(appointment.endsAt()).isEqualTo(Instant.parse("2027-01-12T10:45:00Z"));
        assertThat(appointment.lines())
                .extracting(line -> line.serviceName())
                .containsExactly("Taglio donna test", "Colore test");
        assertThat(appointment.rejectableUntil()).isAfter(NOW);
        // Resta libero solo l'orario che cade nella posa finale del colore.
        assertThat(booking.freeSlots(location, anna, TUESDAY, cutAndColor, true))
                .containsExactly(Instant.parse("2027-01-12T10:15:00Z"));
        assertThatThrownBy(() -> booking.book(request))
                .isInstanceOf(OrbitaException.class)
                .extracting(ex -> ((OrbitaException) ex).getErrorCode())
                .isEqualTo(AgendaErrorCode.SLOT_NOT_AVAILABLE);

        booking.reject(appointment.id(), "Operatrice assente");
        assertThat(booking.get(appointment.id()).status()).isEqualTo(AppointmentStatus.REJECTED);
        assertThat(booking.freeSlots(location, anna, TUESDAY, cutAndColor, true))
                .hasSize(6);
    }

    @Test
    void twoNoShowsBlockOnlineBooking() {
        var cut = List.of(cutAndColor.getFirst());
        var slots = booking.freeSlots(location, anna, TUESDAY, cut, false);
        for (int i = 0; i < 2; i++) {
            var appointment = booking.book(new BookAppointmentRequest(
                    giulia, location, anna, NOW.minusSeconds((i + 1) * 7200L), cut, BookingChannel.STAFF, true));
            booking.markNoShow(appointment.id());
        }
        assertThat(customers.get(giulia).onlineBookingBlocked()).isTrue();

        var online =
                new BookAppointmentRequest(giulia, location, anna, slots.getLast(), cut, BookingChannel.WEB, false);
        assertThatThrownBy(() -> booking.book(online)).hasMessageContaining("bloccata");
        customers.unblockOnlineBooking(giulia);
        var future = booking.book(online);
        assertThatThrownBy(() -> booking.markNoShow(future.id())).hasMessageContaining("non e' ancora iniziato");
    }

    @Test
    void staffAgendaListsAppointmentsWithCustomerAndCanMoveThem() {
        var cut = List.of(cutAndColor.getFirst());
        var slots = booking.freeSlots(location, anna, TUESDAY, cut, false);
        var appointment = booking.book(
                new BookAppointmentRequest(giulia, location, anna, slots.getFirst(), cut, BookingChannel.STAFF, false));
        Instant dayStart = Instant.parse("2027-01-11T23:00:00Z");
        Instant dayEnd = Instant.parse("2027-01-12T23:00:00Z");

        var agenda = booking.agenda(location, dayStart, dayEnd, null, null);
        assertThat(agenda).singleElement().satisfies(entry -> {
            assertThat(entry.customerName()).isEqualTo("Giulia Rossi");
            assertThat(entry.customerPhone()).isEqualTo("+393331234567");
            assertThat(entry.lines()).extracting(line -> line.serviceName()).containsExactly("Taglio donna test");
        });
        // Un utente senza operatore collegato non vede nulla della sola propria agenda.
        assertThat(booking.agenda(location, dayStart, dayEnd, null, UUID.randomUUID()))
                .isEmpty();

        // Lo spostamento ignora l'appuntamento stesso: puo' slittare di 15 minuti sovrapponendosi a se'.
        var moved = booking.reschedule(appointment.id(), new RescheduleAppointmentRequest(anna, slots.get(1), false));
        assertThat(moved.startsAt()).isEqualTo(slots.get(1));
        assertThat(moved.endsAt()).isEqualTo(slots.get(1).plusSeconds(45 * 60));

        var outsideShift = Instant.parse("2027-01-12T15:00:00Z");
        assertThatThrownBy(() -> booking.reschedule(
                        appointment.id(), new RescheduleAppointmentRequest(anna, outsideShift, false)))
                .isInstanceOf(OrbitaException.class)
                .extracting(ex -> ((OrbitaException) ex).getErrorCode())
                .isEqualTo(AgendaErrorCode.SLOT_NOT_AVAILABLE);
        assertThat(booking.reschedule(appointment.id(), new RescheduleAppointmentRequest(anna, outsideShift, true))
                        .forced())
                .isTrue();
    }

    @Test
    void duplicatedNamesAndOverlappingOpeningHoursAreRefused() {
        assertThatThrownBy(() -> catalog.createCategory(new CategoryRequest(" donna TEST ", 1)))
                .hasMessageContaining("Esiste gia'");
        catalog.createSkill(new SkillRequest("Trucco", null));
        assertThatThrownBy(() -> catalog.createSkill(new SkillRequest("trucco", null)))
                .hasMessageContaining("esiste gia'");
        var hours = List.of(
                new OpeningHoursDto(DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(13, 0)),
                new OpeningHoursDto(DayOfWeek.TUESDAY, LocalTime.of(12, 0), LocalTime.of(18, 0)));
        assertThatThrownBy(() -> locations.create(new CreateLocationRequest("Doppia", null, hours)))
                .hasMessageContaining("sovrapposte");
    }
}
