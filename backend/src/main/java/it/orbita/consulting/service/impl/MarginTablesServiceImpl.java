package it.orbita.consulting.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.consulting.dao.ClientCompanyRepository;
import it.orbita.consulting.dao.ClientInvoiceRepository;
import it.orbita.consulting.dao.ProjectRepository;
import it.orbita.consulting.dao.TimesheetRepository;
import it.orbita.consulting.entity.ClientCompany;
import it.orbita.consulting.entity.Project;
import it.orbita.consulting.entity.ProjectLine;
import it.orbita.consulting.model.ConsultingReportType;
import it.orbita.consulting.util.MarginTotals;
import it.orbita.consulting.util.MonthRange;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableBuilder;
import it.orbita.workforce.dto.CostPeriod;
import it.orbita.workforce.service.PayService;

/**
 * Margini: ricavi del lavoro fatto nel periodo, fatturato o no, meno il costo delle ore approvate. Un'ora
 * costa come da contratto di quel giorno, ferie e permessi compresi.
 */
@Service
class MarginTablesServiceImpl {

    private static final String UNASSIGNED = "Senza una persona";

    private final ProjectRepository projects;
    private final ClientCompanyRepository clients;
    private final TimesheetRepository timesheets;
    private final ClientInvoiceRepository invoices;
    private final BillableWorkServiceImpl billable;
    private final ConsultingSettingsServiceImpl settings;
    private final ConsultingScopeServiceImpl scope;
    private final ConsultantServiceImpl consultants;
    private final PayService pay;
    private final ProjectExpenseServiceImpl expenses;

    MarginTablesServiceImpl(
            ProjectRepository projects,
            ClientCompanyRepository clients,
            TimesheetRepository timesheets,
            ClientInvoiceRepository invoices,
            BillableWorkServiceImpl billable,
            ConsultingSettingsServiceImpl settings,
            ConsultingScopeServiceImpl scope,
            ConsultantServiceImpl consultants,
            PayService pay,
            ProjectExpenseServiceImpl expenses) {
        this.projects = projects;
        this.clients = clients;
        this.timesheets = timesheets;
        this.invoices = invoices;
        this.billable = billable;
        this.settings = settings;
        this.scope = scope;
        this.consultants = consultants;
        this.pay = pay;
        this.expenses = expenses;
    }

    /** Ricavo di una riga di commessa nel periodo. */
    private record Earned(UUID lineId, BigDecimal amount) {}

    /** Riga con la sua commessa. */
    private record Place(Project project, ProjectLine line) {}

    DataTable byProject(MonthRange months) {
        List<Project> visible = visibleProjects();
        Map<UUID, Place> places = places(visible);
        Map<UUID, MarginTotals> totals = new HashMap<>();
        for (Earned earned : earned(months, visible)) {
            Place place = places.get(earned.lineId());
            of(totals, place.project().getId()).earn(earned.amount());
        }
        Costs costs = new Costs(pay.hourlyCosts());
        for (TimesheetRepository.WorkedDay work : timesheets.approvedDays(months.first(), months.last())) {
            Place place = places.get(work.getLineId());
            if (place != null) {
                of(totals, place.project().getId())
                        .work(work.getHours(), true, costs.on(work.getEmployeeId(), work.getDayOn()));
            }
        }
        for (ProjectExpenseServiceImpl.Rebill spent : spent(months, visible)) {
            of(totals, spent.project().getId())
                    .spend(spent.expense().total(), spent.expense().rebillable());
        }
        Map<UUID, String> companies =
                clients.findAll().stream().collect(Collectors.toMap(ClientCompany::getId, ClientCompany::getName));
        TableBuilder table = new TableBuilder(ConsultingReportType.MARGIN_BY_PROJECT.title(), months.label())
                .text("Commessa")
                .text("Cliente")
                .hours("Ore")
                .money("Ricavi")
                .money("Costo")
                .money("di cui spese")
                .money("Margine")
                .percent("Margine %");
        MarginTotals all = new MarginTotals();
        for (Project project : visible) {
            MarginTotals sum = totals.get(project.getId());
            if (sum == null) {
                continue;
            }
            all.add(sum);
            table.row(
                    project.getNumber() + " " + project.getTitle(),
                    companies.get(project.getClientId()),
                    sum.billableHours(),
                    sum.revenue(),
                    sum.cost(),
                    sum.expenses(),
                    sum.margin(),
                    sum.marginPercent());
        }
        table.totals(
                "Totale",
                null,
                all.billableHours(),
                all.revenue(),
                all.cost(),
                all.expenses(),
                all.margin(),
                all.marginPercent());
        notes(table, costs);
        return table.build();
    }

    DataTable byConsultant(MonthRange months) {
        List<Project> visible = visibleProjects();
        Map<UUID, Place> places = places(visible);
        ConsultingScopeServiceImpl.Scope seen = scope.current();
        Map<UUID, String> names = consultants.names();
        Map<String, MarginTotals> totals = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        MarginTotals unassigned = new MarginTotals();
        for (Earned earned : earned(months, visible)) {
            UUID person = places.get(earned.lineId()).line().getEmployeeId();
            if (person == null) {
                unassigned.earn(earned.amount());
            } else if (seen.includesPerson(person)) {
                of(totals, names.get(person)).earn(earned.amount());
            }
        }
        Costs costs = new Costs(pay.hourlyCosts());
        for (TimesheetRepository.WorkedDay work : timesheets.approvedDays(months.first(), months.last())) {
            if (seen.includesPerson(work.getEmployeeId())) {
                of(totals, names.get(work.getEmployeeId()))
                        .work(
                                work.getHours(),
                                work.getLineId() != null,
                                costs.on(work.getEmployeeId(), work.getDayOn()));
            }
        }
        for (ProjectExpenseServiceImpl.Rebill spent : spent(months, visible)) {
            UUID person = spent.expense().employeeId();
            if (seen.includesPerson(person)) {
                of(totals, names.get(person))
                        .spend(spent.expense().total(), spent.expense().rebillable());
            }
        }
        TableBuilder table = new TableBuilder(ConsultingReportType.MARGIN_BY_CONSULTANT.title(), months.label())
                .text("Consulente")
                .hours("Ore su commesse")
                .hours("Ore interne")
                .money("Ricavi")
                .money("Costo")
                .money("di cui spese")
                .money("Margine")
                .percent("Margine %");
        MarginTotals all = new MarginTotals();
        totals.forEach((name, sum) -> {
            all.add(sum);
            consultantRow(table, name, sum);
        });
        if (unassigned.revenue().signum() != 0) {
            all.add(unassigned);
            consultantRow(table, UNASSIGNED, unassigned);
        }
        table.totals(
                "Totale",
                all.billableHours(),
                all.internalHours(),
                all.revenue(),
                all.cost(),
                all.expenses(),
                all.margin(),
                all.marginPercent());
        notes(table, costs);
        table.note("Le ore interne approvate, come la formazione, pesano sul costo di chi le ha fatte.");
        return table.build();
    }

    private static void consultantRow(TableBuilder table, String name, MarginTotals sum) {
        table.row(
                name,
                sum.billableHours(),
                sum.internalHours(),
                sum.revenue(),
                sum.cost(),
                sum.expenses(),
                sum.margin(),
                sum.marginPercent());
    }

    private void notes(TableBuilder table, Costs costs) {
        table.note(
                "Ricavi IVA esclusa del lavoro del periodo, anche se non ancora fatturato. Contano solo le ore"
                        + " approvate; i canoni valgono dal mese in cui spettano e gli importi a corpo da quello della consegna.");
        if (!costs.missing.isEmpty()) {
            Map<UUID, String> names = consultants.names();
            table.note("Senza un contratto nei giorni lavorati, quindi senza margine: "
                    + costs.missing.stream().map(names::get).sorted().collect(Collectors.joining(", ")) + ".");
        }
    }

    /** Note spese approvate, nel mese in cui finiscono. */
    private List<ProjectExpenseServiceImpl.Rebill> spent(MonthRange months, List<Project> visible) {
        return expenses.approved(visible).stream()
                .filter(spent -> months.includes(spent.expense().endsOn()))
                .toList();
    }

    private List<Project> visibleProjects() {
        ConsultingScopeServiceImpl.Scope seen = scope.current();
        return projects.findAllWithLines().stream().filter(seen::includes).toList();
    }

    private static Map<UUID, Place> places(List<Project> projects) {
        Map<UUID, Place> places = new HashMap<>();
        projects.forEach(project ->
                project.getLines().forEach(line -> places.put(line.getId(), new Place(project, line))));
        return places;
    }

    private static <K> MarginTotals of(Map<K, MarginTotals> totals, K key) {
        return totals.computeIfAbsent(key, missing -> new MarginTotals());
    }

    /** Il lavoro fatturato alla tariffa della fattura, il resto a quella di oggi. */
    private List<Earned> earned(MonthRange months, List<Project> visible) {
        Set<UUID> lines = places(visible).keySet();
        List<Earned> earned = new ArrayList<>();
        invoices.invoicedAmounts().stream()
                .filter(work -> lines.contains(work.getLineId()))
                .filter(work -> months.includes(work.getMonthOn() == null ? work.getInvoiceMonth() : work.getMonthOn()))
                .forEach(work ->
                        earned.add(new Earned(work.getLineId(), work.getRate().multiply(work.getQuantity()))));
        billable
                .upTo(
                        months.last().withDayOfMonth(1),
                        visible,
                        settings.current().getHoursPerDay())
                .stream()
                .filter(BillableWorkServiceImpl.Work::due)
                .filter(work -> months.includes(
                        work.month() == null
                                ? Objects.requireNonNull(work.line().getEndsOn())
                                : work.month()))
                .forEach(work -> earned.add(new Earned(work.line().getId(), work.amount())));
        return earned;
    }

    /** Costo orario di ognuno, e chi non ne aveva uno. */
    private static final class Costs {

        private final Map<UUID, List<CostPeriod>> periods;
        private final Set<UUID> missing = new HashSet<>();

        Costs(Map<UUID, List<CostPeriod>> periods) {
            this.periods = periods;
        }

        @Nullable
        BigDecimal on(UUID employeeId, LocalDate day) {
            Optional<CostPeriod> period = periods.getOrDefault(employeeId, List.of()).stream()
                    .filter(candidate -> candidate.covers(day))
                    .findFirst();
            if (period.isEmpty()) {
                missing.add(employeeId);
            }
            return period.map(CostPeriod::hourlyCost).orElse(null);
        }
    }
}
