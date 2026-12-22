package it.orbita.consulting.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.consulting.dao.ProjectRepository;
import it.orbita.consulting.dao.TimesheetRepository;
import it.orbita.consulting.entity.Project;
import it.orbita.consulting.entity.ProjectLine;
import it.orbita.consulting.model.ConsultingReportType;
import it.orbita.consulting.model.ProjectStatus;
import it.orbita.consulting.model.TimesheetStatus;
import it.orbita.consulting.util.MarginTotals;
import it.orbita.consulting.util.MonthRange;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableBuilder;
import it.orbita.workforce.dto.EmployeeSummary;
import it.orbita.workforce.dto.WorkDay;
import it.orbita.workforce.service.EmployeeService;
import it.orbita.workforce.service.TeamService;

/** Quanto sono occupate le persone: ore fatturabili nei mesi passati e ore libere nelle prossime settimane. */
@Service
class CapacityTablesServiceImpl {

    private static final DateTimeFormatter WEEK = DateTimeFormatter.ofPattern("d MMM", Locale.ITALIAN);
    private static final BigDecimal HUNDRED = new BigDecimal(100);
    private static final BigDecimal TWO = new BigDecimal(2);
    private static final int PRECISION = 6;

    /** Oltre un anno un budget si considera senza scadenza. */
    private static final int MAX_DAYS_AHEAD = 366;

    private final ProjectRepository projects;
    private final TimesheetRepository timesheets;
    private final ConsultingSettingsServiceImpl settings;
    private final ConsultingScopeServiceImpl scope;
    private final EmployeeService employees;
    private final TeamService team;

    CapacityTablesServiceImpl(
            ProjectRepository projects,
            TimesheetRepository timesheets,
            ConsultingSettingsServiceImpl settings,
            ConsultingScopeServiceImpl scope,
            EmployeeService employees,
            TeamService team) {
        this.projects = projects;
        this.timesheets = timesheets;
        this.settings = settings;
        this.scope = scope;
        this.employees = employees;
        this.team = team;
    }

    private List<EmployeeSummary> people() {
        ConsultingScopeServiceImpl.Scope seen = scope.current();
        return employees.directory().stream()
                .filter(EmployeeSummary::active)
                .filter(person -> seen.includesPerson(person.id()))
                .toList();
    }

    /** Ore di una persona nel periodo. */
    private record Load(BigDecimal workable, BigDecimal billable, BigDecimal internal, BigDecimal waiting) {

        static final Load NONE = new Load(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

        Load plus(Load other) {
            return new Load(
                    workable.add(other.workable),
                    billable.add(other.billable),
                    internal.add(other.internal),
                    waiting.add(other.waiting));
        }

        @Nullable
        Object[] cells(String name) {
            return new @Nullable Object[] {
                name, workable, billable, internal, waiting, MarginTotals.percent(billable, workable)
            };
        }
    }

    DataTable utilization(MonthRange months, LocalDate today) {
        LocalDate last = months.last().isAfter(today) ? today : months.last();
        Map<UUID, List<TimesheetRepository.WorkedDay>> approved =
                timesheets.approvedDays(months.first(), months.last()).stream()
                        .collect(Collectors.groupingBy(TimesheetRepository.WorkedDay::getEmployeeId));
        Map<UUID, BigDecimal> waiting =
                timesheets.hoursByPerson(TimesheetStatus.SUBMITTED, months.first(), months.last()).stream()
                        .collect(Collectors.toMap(
                                TimesheetRepository.PersonHours::getEmployeeId,
                                TimesheetRepository.PersonHours::getHours));
        TableBuilder table = new TableBuilder(ConsultingReportType.UTILIZATION.title(), months.label())
                .text("Consulente")
                .hours("Ore lavorabili")
                .hours("Su commesse")
                .hours("Interne")
                .hours("Da approvare")
                .percent("Fatturabili %");
        Load all = Load.NONE;
        for (EmployeeSummary person : people()) {
            BigDecimal workable = last.isBefore(months.first())
                    ? BigDecimal.ZERO
                    : team.calendar(person.id(), months.first(), last).stream()
                            .map(CapacityTablesServiceImpl::capacity)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
            List<TimesheetRepository.WorkedDay> days = approved.getOrDefault(person.id(), List.of());
            Load load = new Load(
                    workable, sum(days, true), sum(days, false), waiting.getOrDefault(person.id(), BigDecimal.ZERO));
            table.row(load.cells(person.name()));
            all = all.plus(load);
        }
        table.totals(all.cells("Totale"));
        table.note("Ore lavorabili: quelle del contratto meno feste e assenze approvate, fino a oggi."
                + " La percentuale conta solo le ore approvate sulle commesse.");
        return table.build();
    }

    private static BigDecimal sum(List<TimesheetRepository.WorkedDay> days, boolean onProject) {
        return days.stream()
                .filter(day -> (day.getLineId() != null) == onProject)
                .map(TimesheetRepository.WorkedDay::getHours)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal capacity(WorkDay day) {
        return day.hours().subtract(day.absenceHours());
    }

    DataTable availability(LocalDate today, int weeks) {
        List<LocalDate> mondays = Stream.iterate(
                        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), monday -> monday.plusWeeks(1))
                .limit(weeks)
                .toList();
        LocalDate end = mondays.getLast().plusDays(6);
        Map<UUID, List<Assignment>> assignments = assignments();
        TableBuilder table = new TableBuilder(
                        ConsultingReportType.AVAILABILITY.title(), "Ore libere nelle prossime " + weeks + " settimane")
                .text("Consulente")
                .text("Ruolo")
                .date("Libero dal");
        mondays.forEach(monday -> table.hours("Dal " + WEEK.format(monday)));
        Set<String> unknown = new TreeSet<>();
        for (EmployeeSummary person : people()) {
            List<WorkDay> days = team.calendar(person.id(), today, today.plusDays(MAX_DAYS_AHEAD));
            Map<LocalDate, BigDecimal> planned = new HashMap<>();
            for (Assignment assignment : assignments.getOrDefault(person.id(), List.of())) {
                if (!plan(assignment, days, planned)) {
                    unknown.add(assignment.project().getNumber());
                }
            }
            table.row(availabilityRow(person, mondays, days, planned));
        }
        table.note("Le ore libere sono quelle del contratto, meno feste, assenze e lavoro previsto. Il lavoro previsto"
                + " viene dall'impegno scritto sulla commessa; se manca, il budget rimasto si divide fino alla fine."
                + " Un numero negativo dice che il lavoro previsto supera le ore.");
        table.note("Libero dal: prima settimana con almeno metà delle ore libere, entro " + WEEK.format(end) + ".");
        if (!unknown.isEmpty()) {
            table.note("Canoni e lavori a corpo senza un impegno previsto, quindi non contati: "
                    + String.join(", ", unknown) + ".");
        }
        return table.build();
    }

    private static @Nullable Object[] availabilityRow(
            EmployeeSummary person, List<LocalDate> mondays, List<WorkDay> days, Map<LocalDate, BigDecimal> planned) {
        List<@Nullable Object> row = new ArrayList<>();
        row.add(person.name());
        row.add(person.jobTitle());
        LocalDate freeFrom = null;
        List<BigDecimal> cells = new ArrayList<>();
        for (LocalDate monday : mondays) {
            LocalDate sunday = monday.plusDays(6);
            BigDecimal capacity = BigDecimal.ZERO;
            BigDecimal busy = BigDecimal.ZERO;
            for (WorkDay day : days) {
                if (!day.day().isBefore(monday) && !day.day().isAfter(sunday)) {
                    capacity = capacity.add(capacity(day));
                    busy = busy.add(planned.getOrDefault(day.day(), BigDecimal.ZERO));
                }
            }
            BigDecimal free = capacity.subtract(busy).setScale(1, RoundingMode.HALF_UP);
            cells.add(free);
            if (freeFrom == null && capacity.signum() > 0 && free.multiply(TWO).compareTo(capacity) >= 0) {
                freeFrom =
                        monday.isBefore(days.getFirst().day()) ? days.getFirst().day() : monday;
            }
        }
        row.add(freeFrom);
        row.addAll(cells);
        return row.toArray();
    }

    /**
     * Lavoro ancora da fare di una persona su una riga di commessa.
     *
     * @param left ore di budget rimaste; nulle se il budget non e' in ore
     */
    private record Assignment(
            Project project, ProjectLine line, @Nullable BigDecimal left) {

        boolean covers(LocalDate day) {
            return started(project.getStartsOn(), day)
                    && started(line.getStartsOn(), day)
                    && !ended(project.getEndsOn(), day)
                    && !ended(line.getEndsOn(), day);
        }

        boolean hasEnd() {
            return project.getEndsOn() != null || line.getEndsOn() != null;
        }

        private static boolean started(@Nullable LocalDate start, LocalDate day) {
            return start == null || !start.isAfter(day);
        }

        private static boolean ended(@Nullable LocalDate end, LocalDate day) {
            return end != null && end.isBefore(day);
        }
    }

    private Map<UUID, List<Assignment>> assignments() {
        BigDecimal hoursPerDay = settings.current().getHoursPerDay();
        Map<UUID, BigDecimal> used =
                timesheets.hoursByLine(List.of(TimesheetStatus.SUBMITTED, TimesheetStatus.APPROVED)).stream()
                        .collect(Collectors.toMap(
                                TimesheetRepository.LineHours::getLineId, TimesheetRepository.LineHours::getHours));
        Map<UUID, List<Assignment>> result = new HashMap<>();
        for (Project project : projects.findAllWithLines()) {
            if (project.getStatus() != ProjectStatus.ACTIVE) {
                continue;
            }
            for (ProjectLine line : project.getLines()) {
                if (line.getEmployeeId() == null) {
                    continue;
                }
                BigDecimal budget = switch (line.getUnit()) {
                    case HOUR -> line.getBudget();
                    case DAY -> line.getBudget().multiply(hoursPerDay);
                    case MONTH, FIXED -> null;
                };
                BigDecimal left = budget == null
                        ? null
                        : budget.subtract(used.getOrDefault(line.getId(), BigDecimal.ZERO))
                                .max(BigDecimal.ZERO);
                result.computeIfAbsent(line.getEmployeeId(), id -> new ArrayList<>())
                        .add(new Assignment(project, line, left));
            }
        }
        return result;
    }

    /** Aggiunge le ore previste ai giorni; falso se non si sa quante sono. */
    private static boolean plan(Assignment assignment, List<WorkDay> days, Map<LocalDate, BigDecimal> planned) {
        List<WorkDay> covered =
                days.stream().filter(day -> assignment.covers(day.day())).toList();
        Integer percent = assignment.line().getAllocationPercent();
        BigDecimal left = assignment.left();
        if (percent == null && left == null) {
            return covered.isEmpty();
        }
        BigDecimal share;
        if (percent != null) {
            share = BigDecimal.valueOf(percent).divide(HUNDRED, PRECISION, RoundingMode.HALF_UP);
        } else if (assignment.hasEnd()) {
            BigDecimal capacity =
                    covered.stream().map(CapacityTablesServiceImpl::capacity).reduce(BigDecimal.ZERO, BigDecimal::add);
            share = capacity.signum() == 0 ? BigDecimal.ZERO : left.divide(capacity, PRECISION, RoundingMode.HALF_UP);
        } else {
            share = BigDecimal.ONE;
        }
        for (WorkDay day : covered) {
            BigDecimal hours = capacity(day).multiply(share);
            if (left != null) {
                hours = hours.min(left);
                left = left.subtract(hours);
            }
            planned.merge(day.day(), hours, BigDecimal::add);
        }
        return true;
    }
}
