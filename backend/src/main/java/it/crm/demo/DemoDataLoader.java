package it.crm.demo;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import it.crm.agenda.AgendaSetup;
import it.crm.shared.tenancy.TenantContext;
import it.crm.tenant.Location;
import it.crm.tenant.LocationRepository;
import it.crm.tenant.ModuleCode;
import it.crm.tenant.OpeningHours;
import it.crm.tenant.Sector;
import it.crm.tenant.TenantRepository;
import it.crm.tenant.TenantService;

/**
 * Con il profilo "demo" crea un salone di esempio se il database e' vuoto.
 * Categorie, competenze e servizi arrivano dal template di settore.
 */
@Component
@Profile("demo")
class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    private final TenantRepository tenantRepository;
    private final TenantService tenants;
    private final LocationRepository locations;
    private final AgendaSetup agenda;

    DemoDataLoader(TenantRepository tenantRepository, TenantService tenants, LocationRepository locations,
            AgendaSetup agenda) {
        this.tenantRepository = tenantRepository;
        this.tenants = tenants;
        this.locations = locations;
        this.agenda = agenda;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (tenantRepository.count() > 0) {
            return;
        }
        var tenant = tenants.create("Salone Demo", Sector.HAIRDRESSER, Set.of(ModuleCode.AGENDA));
        TenantContext.set(tenant.getId());
        try {
            var workdays = EnumSet.range(DayOfWeek.TUESDAY, DayOfWeek.SATURDAY);
            var location = new Location("Sede centro", "Via Roma 1");
            List<OpeningHours> hours = new ArrayList<>();
            workdays.forEach(d -> hours.add(new OpeningHours(d, LocalTime.of(9, 0), LocalTime.of(19, 0))));
            location.replaceOpeningHours(hours);
            var locationId = locations.save(location).getId();

            var women = List.of("Taglio", "Piega", "Colore");
            record Staff(String name, int priority, List<String> skills) {
            }
            for (var s : List.of(new Staff("Anna", 1, women), new Staff("Carla", 2, women),
                    new Staff("Diego", 3, women), new Staff("Elisa", 4, women),
                    new Staff("Marco", 5, List.of("Taglio uomo", "Barba")))) {
                var operatorId = agenda.createOperator(s.name(), s.priority(), Set.of(locationId), s.skills());
                workdays.forEach(d -> agenda.addWeeklyShift(operatorId, locationId, d, LocalTime.of(9, 0),
                        LocalTime.of(18, 0)));
            }
            log.info("Tenant demo creato: {} (usa questo id come X-Tenant-ID)", tenant.getId());
        } finally {
            TenantContext.clear();
        }
    }
}
