package it.crm.agenda.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.crm.tenant.Sector;

/**
 * Template di settore: categorie, competenze e servizi di partenza, poi modificabili dall'admin.
 * Gira in una transazione nuova perche' la sessione Hibernate deve aprirsi con il tenant appena creato.
 */
@Service
public class SectorTemplates {

    private final StaffCategoryRepository categories;
    private final SkillRepository skills;
    private final ServiceOfferingRepository services;

    SectorTemplates(StaffCategoryRepository categories, SkillRepository skills, ServiceOfferingRepository services) {
        this.categories = categories;
        this.skills = skills;
        this.services = services;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void apply(Sector sector) {
        switch (sector) {
            case HAIRDRESSER -> hairdresser();
            case MECHANIC -> mechanic();
        }
    }

    private void hairdresser() {
        var women = categories.save(new StaffCategory("Parrucchiere donna", 1));
        var men = categories.save(new StaffCategory("Parrucchiere uomo", 2));
        var cut = skills.save(new Skill("Taglio", women.getId()));
        var blowDry = skills.save(new Skill("Piega", women.getId()));
        var color = skills.save(new Skill("Colore", women.getId()));
        var menCut = skills.save(new Skill("Taglio uomo", men.getId()));
        var beard = skills.save(new Skill("Barba", men.getId()));

        service("Taglio donna", women, "30.00", List.of(new ServicePhase("Taglio", 45, true)), cut);
        service("Piega", women, "20.00", List.of(new ServicePhase("Piega", 30, true)), blowDry);
        service("Colore", women, "50.00", List.of(new ServicePhase("Applicazione", 30, true),
                new ServicePhase("Posa", 30, false), new ServicePhase("Risciacquo", 15, true)), color);
        service("Taglio uomo", men, "20.00", List.of(new ServicePhase("Taglio", 30, true)), menCut);
        service("Barba", men, "15.00", List.of(new ServicePhase("Barba", 20, true)), beard);
    }

    private void mechanic() {
        var mechanics = categories.save(new StaffCategory("Meccanico", 1));
        var electrics = categories.save(new StaffCategory("Elettrauto", 2));
        var service = skills.save(new Skill("Tagliando", mechanics.getId()));
        var tyres = skills.save(new Skill("Gomme", mechanics.getId()));
        var diagnosis = skills.save(new Skill("Diagnosi elettronica", electrics.getId()));

        service("Tagliando", mechanics, "150.00", List.of(new ServicePhase("Tagliando", 90, true)), service);
        service("Cambio gomme", mechanics, "40.00", List.of(new ServicePhase("Cambio gomme", 45, true)), tyres);
        service("Diagnosi", electrics, "60.00", List.of(new ServicePhase("Diagnosi", 60, true)), diagnosis);
    }

    private void service(String name, StaffCategory category, String price, List<ServicePhase> phases, Skill skill) {
        services.save(new ServiceOffering(name, category.getId(), new BigDecimal(price), phases, Set.of(skill.getId())));
    }
}
