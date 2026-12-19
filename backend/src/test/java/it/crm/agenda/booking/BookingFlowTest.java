package it.crm.agenda.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

import it.crm.agenda.catalog.ServiceOffering;
import it.crm.agenda.catalog.ServiceOfferingRepository;
import it.crm.agenda.catalog.ServicePhase;
import it.crm.agenda.catalog.Skill;
import it.crm.agenda.catalog.SkillRepository;
import it.crm.agenda.catalog.StaffCategory;
import it.crm.agenda.catalog.StaffCategoryRepository;
import it.crm.agenda.staff.Operator;
import it.crm.agenda.staff.OperatorRepository;
import it.crm.agenda.staff.WorkShift;
import it.crm.agenda.staff.WorkShiftRepository;
import it.crm.customer.Customer;
import it.crm.customer.CustomerService;
import it.crm.shared.tenancy.TenantContext;
import it.crm.tenant.Location;
import it.crm.tenant.LocationRepository;
import it.crm.tenant.ModuleCode;
import it.crm.tenant.OpeningHours;
import it.crm.tenant.Sector;
import it.crm.tenant.TenantService;

/** Flusso completo su H2: proposta operatori, slot, prenotazione online, rifiuto, no-show. */
@SpringBootTest
@ActiveProfiles("test")
@Import(BookingFlowTest.FixedClock.class)
class BookingFlowTest {

    /** Lunedi' 11 gennaio 2027, 08:00 ora di Roma. */
    static final Instant NOW = Instant.parse("2027-01-11T07:00:00Z");
    static final LocalDate TUESDAY = LocalDate.of(2027, 1, 12);

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired TenantService tenants;
    @Autowired LocationRepository locations;
    @Autowired StaffCategoryRepository categories;
    @Autowired SkillRepository skills;
    @Autowired ServiceOfferingRepository services;
    @Autowired OperatorRepository operators;
    @Autowired WorkShiftRepository shifts;
    @Autowired CustomerService customers;
    @Autowired BookingService booking;

    UUID tenantId;
    UUID location;
    Operator anna;
    Customer giulia;
    List<UUID> cutAndColor;

    @BeforeEach
    void setUp() {
        var tenant = tenants.create("Salone Test", Sector.HAIRDRESSER, Set.of(ModuleCode.AGENDA));
        tenantId = tenant.getId();
        TenantContext.set(tenantId);

        var loc = new Location("Centro", "Via Roma 1");
        loc.replaceOpeningHours(List.of(new OpeningHours(DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(19, 0))));
        location = locations.save(loc).getId();

        var women = categories.save(new StaffCategory("Parrucchiere donna", 1));
        var cut = skills.save(new Skill("Taglio", women.getId()));
        var color = skills.save(new Skill("Colore", women.getId()));
        var cutService = services.save(new ServiceOffering("Taglio donna", women.getId(), new BigDecimal("30.00"),
                List.of(new ServicePhase("Taglio", 45, true)), Set.of(cut.getId())));
        var colorService = services.save(new ServiceOffering("Colore", women.getId(), new BigDecimal("50.00"),
                List.of(new ServicePhase("Applicazione", 30, true), new ServicePhase("Posa", 30, false)),
                Set.of(color.getId())));
        cutAndColor = List.of(cutService.getId(), colorService.getId());

        var a = new Operator("Anna", 1, Set.of(location));
        a.addSkills(Set.of(cut.getId(), color.getId()));
        anna = operators.save(a);
        var bruno = new Operator("Bruno", 2, Set.of(location));
        bruno.addSkills(Set.of(cut.getId()));
        operators.save(bruno);

        shifts.save(new WorkShift(anna.getId(), location, DayOfWeek.TUESDAY, LocalTime.of(10, 0), LocalTime.of(13, 0)));
        giulia = customers.findOrCreate("Giulia", "Rossi", "333 1234567", "giulia@example.com", false);
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    void sectorTemplateIsLoadedIntoTheNewTenant() {
        var all = services.findByActiveTrueOrderBySortOrderAsc();
        assertThat(all).extracting(ServiceOffering::getName).contains("Piega", "Barba");
        assertThat(all).allSatisfy(s -> assertThat(s.getTenantId()).isEqualTo(tenantId));
    }

    @Test
    void onlineBookingIsConfirmedButRejectable() {
        var proposal = booking.proposeOperators(location, cutAndColor);
        assertThat(proposal.proposed()).extracting(Operator::getDisplayName).containsExactly("Anna");

        // Taglio 45 + Colore 60 = 105 minuti nella finestra 10:00-13:00 => 10:00 ... 11:15
        var slots = booking.freeSlots(location, anna.getId(), TUESDAY, cutAndColor, true);
        assertThat(slots).hasSize(6).first().isEqualTo(Instant.parse("2027-01-12T09:00:00Z"));

        var request = new BookingService.BookingRequest(giulia.getId(), location, anna.getId(), slots.getFirst(),
                cutAndColor, BookingChannel.WEB, false);
        var appointment = booking.book(request);

        assertThat(appointment.getEndsAt()).isEqualTo(Instant.parse("2027-01-12T10:45:00Z"));
        assertThat(appointment.getLines()).extracting(AppointmentLine::getServiceName)
                .containsExactly("Taglio donna", "Colore");
        assertThat(appointment.isRejectable(NOW)).isTrue();
        assertThat(booking.freeSlots(location, anna.getId(), TUESDAY, cutAndColor, true)).isEmpty();
        assertThatThrownBy(() -> booking.book(request)).isInstanceOf(IllegalStateException.class);

        booking.reject(appointment.getId(), "Operatrice assente");
        assertThat(booking.get(appointment.getId()).getStatus()).isEqualTo(AppointmentStatus.REJECTED);
        assertThat(booking.freeSlots(location, anna.getId(), TUESDAY, cutAndColor, true)).hasSize(6);
    }

    @Test
    void twoNoShowsBlockOnlineBooking() {
        var slots = booking.freeSlots(location, anna.getId(), TUESDAY, List.of(cutAndColor.getFirst()), false);
        for (int i = 0; i < 2; i++) {
            var a = booking.book(new BookingService.BookingRequest(giulia.getId(), location, anna.getId(),
                    slots.get(i * 4), List.of(cutAndColor.getFirst()), BookingChannel.STAFF, false));
            booking.markNoShow(a.getId());
        }
        assertThat(customers.get(giulia.getId()).isOnlineBookingBlocked()).isTrue();

        var online = new BookingService.BookingRequest(giulia.getId(), location, anna.getId(), slots.getLast(),
                List.of(cutAndColor.getFirst()), BookingChannel.WEB, false);
        assertThatThrownBy(() -> booking.book(online)).hasMessageContaining("bloccata");
    }
}
