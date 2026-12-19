package it.crm.agenda.staff;

import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.crm.agenda.catalog.Skill;
import it.crm.agenda.catalog.SkillRepository;

/** Gestione staff, inclusa l'assegnazione rapida delle competenze (RF-05). */
@Service
public class StaffService {

    private final OperatorRepository operators;
    private final SkillRepository skills;

    StaffService(OperatorRepository operators, SkillRepository skills) {
        this.operators = operators;
        this.skills = skills;
    }

    @Transactional
    public Operator assignAllSkills(UUID operatorId) {
        Operator operator = get(operatorId);
        operator.addSkills(skills.findAll().stream().filter(Skill::isActive).map(Skill::getId).toList());
        return operator;
    }

    @Transactional
    public Operator assignAllSkillsOfCategory(UUID operatorId, UUID categoryId) {
        Operator operator = get(operatorId);
        operator.addCategory(categoryId);
        operator.addSkills(skills.findByCategoryId(categoryId).stream().filter(Skill::isActive)
                .map(Skill::getId).toList());
        return operator;
    }

    @Transactional(readOnly = true)
    public Operator get(UUID operatorId) {
        return operators.findById(operatorId)
                .orElseThrow(() -> new NoSuchElementException("Operatore non trovato: " + operatorId));
    }
}
