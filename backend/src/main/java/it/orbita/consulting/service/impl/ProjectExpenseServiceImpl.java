package it.orbita.consulting.service.impl;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.consulting.dao.ClientInvoiceRepository;
import it.orbita.consulting.dao.ProjectRepository;
import it.orbita.consulting.entity.Project;
import it.orbita.consulting.model.ProjectStatus;
import it.orbita.workforce.dto.TargetExpense;
import it.orbita.workforce.dto.WorkTarget;
import it.orbita.workforce.service.ExpenseService;
import it.orbita.workforce.service.WorkTargetSource;

/** Spese delle commesse: quali si possono scegliere in una nota spese e quali vanno riaddebitate al cliente. */
@Service
@Transactional(readOnly = true)
class ProjectExpenseServiceImpl implements WorkTargetSource {

    /** Distingue le spese dal lavoro fra le chiavi delle righe di una proposta. */
    private static final String PREFIX = "E_";

    private final ProjectRepository projects;
    private final ClientInvoiceRepository invoices;
    private final ObjectProvider<ExpenseService> expenses;

    /** La Gestione personale chiede qui le commesse e risponde sulle spese: si trova solo quando serve. */
    ProjectExpenseServiceImpl(
            ProjectRepository projects, ClientInvoiceRepository invoices, ObjectProvider<ExpenseService> expenses) {
        this.projects = projects;
        this.invoices = invoices;
        this.expenses = expenses;
    }

    @Override
    public List<WorkTarget> targets(UUID employeeId) {
        return projects.findAllWithLines().stream()
                .filter(project -> project.getStatus() == ProjectStatus.ACTIVE)
                .filter(project -> employeeId.equals(project.getManagerId())
                        || project.getLines().stream().anyMatch(line -> employeeId.equals(line.getEmployeeId())))
                .map(project -> new WorkTarget(project.getId(), HoursConfirmationServiceImpl.name(project)))
                .toList();
    }

    @Override
    public boolean charged(UUID reportId) {
        return invoices.chargedExpenses().contains(reportId);
    }

    /** Nota spese da riaddebitare. */
    record Rebill(Project project, TargetExpense expense) {

        String key() {
            return PREFIX + expense.reportId();
        }

        String description() {
            return "Rimborso spese: " + expense.title();
        }

        LocalDate month() {
            return expense.endsOn().withDayOfMonth(1);
        }
    }

    static boolean isKey(String key) {
        return key.startsWith(PREFIX);
    }

    /** Spese approvate di queste commesse, non ancora riaddebitate, finite entro il mese indicato. */
    List<Rebill> toRebill(LocalDate month, List<Project> among) {
        Set<UUID> charged = new HashSet<>(invoices.chargedExpenses());
        return approved(among).stream()
                .filter(rebill -> rebill.expense().rebillable().signum() > 0)
                .filter(rebill -> !rebill.month().isAfter(month))
                .filter(rebill -> !charged.contains(rebill.expense().reportId()))
                .toList();
    }

    /** Tutte le spese approvate di queste commesse. */
    List<Rebill> approved(List<Project> among) {
        Map<UUID, Project> byId = among.stream().collect(Collectors.toMap(Project::getId, Function.identity()));
        return expenses.getObject().onTargets(byId.keySet()).stream()
                .map(expense -> new Rebill(byId.get(expense.targetId()), expense))
                .toList();
    }
}
