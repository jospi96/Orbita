package it.orbita.demo;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumSet;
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
import org.springframework.stereotype.Component;

import it.orbita.agenda.dto.CreateOperatorRequest;
import it.orbita.agenda.dto.SkillResponse;
import it.orbita.agenda.dto.WorkShiftRequest;
import it.orbita.agenda.service.CatalogService;
import it.orbita.agenda.service.StaffService;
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

    DemoDataLoader(
            TenantService tenants,
            LocationService locations,
            CatalogService catalog,
            StaffService staff,
            UserService users) {
        this.tenants = tenants;
        this.locations = locations;
        this.catalog = catalog;
        this.staff = staff;
        this.users = users;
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
        users.addMember(
                new CreateUserRequest("anna@salone-demo.it", "Anna", "Demo-staff-2026", Set.of(SystemRole.OPERATOR)));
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
        for (DemoOperator member : team) {
            Set<UUID> skillIds = member.skills().stream().map(skills::get).collect(Collectors.toSet());
            UUID operatorId = staff.createOperator(
                            new CreateOperatorRequest(member.name(), member.priority(), Set.of(locationId), skillIds))
                    .id();
            WORKDAYS.forEach(day -> staff.addWeeklyShift(
                    operatorId, new WorkShiftRequest(locationId, day, LocalTime.of(9, 0), LocalTime.of(18, 0))));
        }
    }
}
