package it.crm.agenda;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.crm.agenda.catalog.SkillRepository;
import it.crm.agenda.catalog.Skill;
import it.crm.agenda.staff.Operator;
import it.crm.agenda.staff.OperatorRepository;
import it.crm.agenda.staff.WorkShift;
import it.crm.agenda.staff.WorkShiftRepository;

/** Facciata pubblica per configurare lo staff da altri moduli (onboarding, import, demo). */
@Service
public class AgendaSetup {

    private final OperatorRepository operators;
    private final WorkShiftRepository shifts;
    private final SkillRepository skills;

    AgendaSetup(OperatorRepository operators, WorkShiftRepository shifts, SkillRepository skills) {
        this.operators = operators;
        this.shifts = shifts;
        this.skills = skills;
    }

    /** Crea un operatore con le competenze indicate per nome (es. "Taglio", "Colore"). */
    @Transactional
    public UUID createOperator(String name, int priority, Set<UUID> locationIds, Collection<String> skillNames) {
        var operator = new Operator(name, priority, locationIds);
        operator.addSkills(skills.findAll().stream().filter(s -> skillNames.contains(s.getName()))
                .map(Skill::getId).toList());
        return operators.save(operator).getId();
    }

    @Transactional
    public void addWeeklyShift(UUID operatorId, UUID locationId, DayOfWeek day, LocalTime from, LocalTime to) {
        shifts.save(new WorkShift(operatorId, locationId, day, from, to));
    }
}
