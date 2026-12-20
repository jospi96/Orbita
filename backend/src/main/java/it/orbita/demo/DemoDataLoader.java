package it.orbita.demo;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import it.orbita.agenda.dto.BookAppointmentRequest;
import it.orbita.agenda.dto.CreateOperatorRequest;
import it.orbita.agenda.dto.ServiceResponse;
import it.orbita.agenda.dto.SkillResponse;
import it.orbita.agenda.dto.UpdateOperatorRequest;
import it.orbita.agenda.dto.WorkShiftRequest;
import it.orbita.agenda.model.BookingChannel;
import it.orbita.agenda.service.BookingService;
import it.orbita.agenda.service.CatalogService;
import it.orbita.agenda.service.StaffService;
import it.orbita.customer.dto.IdentifyCustomerRequest;
import it.orbita.customer.service.CustomerService;
import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.CreateLocationRequest;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.dto.OpeningHoursDto;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.LocationService;
import it.orbita.tenant.service.TenantService;

/**
 * Con il profilo "demo" crea un salone di esempio se il database e' vuoto.
 * Categorie, competenze e servizi arrivano dal template di settore.
 */
@Component
@Profile("demo")
@Order(1)
class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);
    private static final String DEMO_TENANT = "Salone Demo";
    private static final Set<DayOfWeek> WORKDAYS = EnumSet.range(DayOfWeek.TUESDAY, DayOfWeek.SATURDAY);

    private record DemoOperator(String name, int priority, List<String> skills) {}

    private final TenantService tenants;
    private final LocationService locations;
    private final CatalogService catalog;
    private final StaffService staff;
    private final UserService users;
    private final CustomerService customers;
    private final BookingService booking;
    private final Clock clock;

    DemoDataLoader(
            TenantService tenants,
            LocationService locations,
            CatalogService catalog,
            StaffService staff,
            UserService users,
            CustomerService customers,
            BookingService booking,
            Clock clock) {
        this.tenants = tenants;
        this.locations = locations;
        this.catalog = catalog;
        this.staff = staff;
        this.users = users;
        this.customers = customers;
        this.booking = booking;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!tenants.exists()) {
            var tenant =
                    tenants.create(new CreateTenantRequest(DEMO_TENANT, Sector.HAIRDRESSER, Set.of(ModuleCode.AGENDA)));
            TenantContext.runAs(tenant.id(), this::populate);
            log.info("Tenant demo creato: {}", tenant.id());
        }
        tenants.findAll().stream()
                .filter(tenant -> tenant.name().equals(DEMO_TENANT))
                .findFirst()
                .ifPresent(tenant -> TenantContext.runAs(tenant.id(), this::ensureStaffAccounts));
    }

    /** Account di prova dello staff, creati anche nei database demo nati prima del login. */
    private void ensureStaffAccounts() {
        if (!users.listMembers().isEmpty()) {
            return;
        }
        users.addMember(new CreateUserRequest(
                "admin@salone-demo.it", "Amministratore demo", "Demo-admin-2026", Set.of(SystemRole.ADMIN)));
        UUID annaUser = users.addMember(new CreateUserRequest(
                        "anna@salone-demo.it", "Anna", "Demo-staff-2026", Set.of(SystemRole.OPERATOR)))
                .userId();
        // L'account di Anna vede la propria agenda: lo si collega all'operatrice Anna.
        staff.listOperators().stream()
                .filter(operator -> operator.displayName().equals("Anna"))
                .findFirst()
                .ifPresent(operator -> staff.updateOperator(
                        operator.id(),
                        new UpdateOperatorRequest(
                                operator.displayName(),
                                operator.priority(),
                                operator.bookableOnline(),
                                operator.active(),
                                operator.locationIds(),
                                "#DB2777",
                                annaUser)));
        log.info("Account demo: admin@salone-demo.it / Demo-admin-2026, anna@salone-demo.it / Demo-staff-2026");
    }

    private void populate() {
        List<OpeningHoursDto> hours = WORKDAYS.stream()
                .map(day -> new OpeningHoursDto(day, LocalTime.of(9, 0), LocalTime.of(19, 0)))
                .toList();
        UUID locationId = locations
                .create(new CreateLocationRequest("Sede centro", "Via Roma 1", hours))
                .id();
        Map<String, UUID> skills =
                catalog.listSkills().stream().collect(Collectors.toMap(SkillResponse::name, SkillResponse::id));

        List<String> women = List.of("Taglio", "Piega", "Colore");
        List<DemoOperator> team = List.of(
                new DemoOperator("Anna", 1, women),
                new DemoOperator("Carla", 2, women),
                new DemoOperator("Diego", 3, women),
                new DemoOperator("Elisa", 4, women),
                new DemoOperator("Marco", 5, List.of("Taglio uomo", "Barba")));
        Map<String, UUID> operators = new HashMap<>();
        for (DemoOperator member : team) {
            Set<UUID> skillIds = member.skills().stream().map(skills::get).collect(Collectors.toSet());
            UUID operatorId = staff.createOperator(
                            new CreateOperatorRequest(member.name(), member.priority(), Set.of(locationId), skillIds))
                    .id();
            operators.put(member.name(), operatorId);
            WORKDAYS.forEach(day -> staff.addWeeklyShift(
                    operatorId, new WorkShiftRequest(locationId, day, LocalTime.of(9, 0), LocalTime.of(18, 0))));
        }
        bookSampleDay(locationId, operators);
    }

    /** Qualche appuntamento nel prossimo giorno lavorativo, per vedere l'agenda piena. */
    private void bookSampleDay(UUID locationId, Map<String, UUID> operators) {
        ZoneId zone = ZoneId.of("Europe/Rome");
        LocalDate day = LocalDate.now(clock.withZone(zone)).plusDays(1);
        while (!WORKDAYS.contains(day.getDayOfWeek())) {
            day = day.plusDays(1);
        }
        Map<String, UUID> services =
                catalog.listServices().stream().collect(Collectors.toMap(ServiceResponse::name, ServiceResponse::id));
        List<Object[]> samples = List.of(
                new Object[] {"Giulia", "Rossi", "3331112233", "Anna", "09:00", "Taglio donna"},
                new Object[] {"Marta", "Bianchi", "3332223344", "Anna", "10:30", "Colore"},
                new Object[] {"Sara", "Verdi", "3333334455", "Carla", "09:30", "Piega"},
                new Object[] {"Luca", "Neri", "3334445566", "Marco", "11:00", "Taglio uomo"},
                new Object[] {"Paolo", "Gallo", "3335556677", "Marco", "15:00", "Barba"},
                new Object[] {"Elena", "Costa", "3336667788", "Diego", "14:00", "Taglio donna"});
        for (Object[] sample : samples) {
            UUID customerId = customers
                    .identify(new IdentifyCustomerRequest(
                            (String) sample[0], (String) sample[1], (String) sample[2], null, true, false))
                    .id();
            Instant startsAt =
                    day.atTime(LocalTime.parse((String) sample[4])).atZone(zone).toInstant();
            booking.book(new BookAppointmentRequest(
                    customerId,
                    locationId,
                    operators.get((String) sample[3]),
                    startsAt,
                    List.of(services.get((String) sample[5])),
                    BookingChannel.STAFF,
                    false));
        }
    }
}
