package it.orbita.agenda.service.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.agenda.dao.ServiceOfferingRepository;
import it.orbita.agenda.dao.SkillRepository;
import it.orbita.agenda.dao.StaffCategoryRepository;
import it.orbita.agenda.entity.ServiceOffering;
import it.orbita.agenda.entity.ServicePhase;
import it.orbita.agenda.entity.Skill;
import it.orbita.agenda.entity.StaffCategory;
import it.orbita.agenda.service.SectorTemplateService;
import it.orbita.tenant.model.Sector;

/**
 * Template di settore: categorie, competenze e servizi di partenza, poi modificabili dall'admin.
 * Gira in una transazione nuova perche' la sessione Hibernate deve aprirsi con il tenant appena creato.
 */
@Service
class SectorTemplateServiceImpl implements SectorTemplateService {

    private final StaffCategoryRepository categories;
    private final SkillRepository skills;
    private final ServiceOfferingRepository services;

    SectorTemplateServiceImpl(
            StaffCategoryRepository categories, SkillRepository skills, ServiceOfferingRepository services) {
        this.categories = categories;
        this.skills = skills;
        this.services = services;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void apply(Sector sector) {
        switch (sector) {
            case HAIRDRESSER -> hairdresser();
            case MECHANIC -> mechanic();
            // Il commercio non ha un catalogo di servizi predefinito: l'azienda crea i suoi.
            case RETAIL -> {}
            default -> throw new IllegalArgumentException("Nessun template per il settore " + sector);
        }
    }

    private void hairdresser() {
        StaffCategory women = categories.save(new StaffCategory("Parrucchiere donna", 1));
        StaffCategory men = categories.save(new StaffCategory("Parrucchiere uomo", 2));
        Skill cut = skills.save(new Skill("Taglio", women.getId()));
        Skill blowDry = skills.save(new Skill("Piega", women.getId()));
        Skill color = skills.save(new Skill("Colore", women.getId()));
        Skill menCut = skills.save(new Skill("Taglio uomo", men.getId()));
        Skill beard = skills.save(new Skill("Barba", men.getId()));

        service("Taglio donna", women, "30.00", List.of(new ServicePhase("Taglio", 45, true)), cut);
        service("Piega", women, "20.00", List.of(new ServicePhase("Piega", 30, true)), blowDry);
        service(
                "Colore",
                women,
                "50.00",
                List.of(
                        new ServicePhase("Applicazione", 30, true),
                        new ServicePhase("Posa", 30, false),
                        new ServicePhase("Risciacquo", 15, true)),
                color);
        service("Taglio uomo", men, "20.00", List.of(new ServicePhase("Taglio", 30, true)), menCut);
        service("Barba", men, "15.00", List.of(new ServicePhase("Barba", 20, true)), beard);
    }

    private void mechanic() {
        StaffCategory mechanics = categories.save(new StaffCategory("Meccanico", 1));
        StaffCategory electrics = categories.save(new StaffCategory("Elettrauto", 2));
        Skill maintenance = skills.save(new Skill("Tagliando", mechanics.getId()));
        Skill tyres = skills.save(new Skill("Gomme", mechanics.getId()));
        Skill diagnosis = skills.save(new Skill("Diagnosi elettronica", electrics.getId()));

        service("Tagliando", mechanics, "150.00", List.of(new ServicePhase("Tagliando", 90, true)), maintenance);
        service("Cambio gomme", mechanics, "40.00", List.of(new ServicePhase("Cambio gomme", 45, true)), tyres);
        service("Diagnosi", electrics, "60.00", List.of(new ServicePhase("Diagnosi", 60, true)), diagnosis);
    }

    private void service(String name, StaffCategory category, String price, List<ServicePhase> phases, Skill skill) {
        services.save(
                new ServiceOffering(name, category.getId(), new BigDecimal(price), phases, Set.of(skill.getId())));
    }
}
