package it.orbita.workforce.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableBuilder;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.table.TableFormat;
import it.orbita.shared.table.TableWriter;
import it.orbita.workforce.dao.EmployeeRepository;
import it.orbita.workforce.dao.LeaveRepository;
import it.orbita.workforce.dto.Attendance;
import it.orbita.workforce.dto.AttendanceDay;
import it.orbita.workforce.dto.WorkedMonth;
import it.orbita.workforce.entity.Employee;
import it.orbita.workforce.entity.Leave;
import it.orbita.workforce.model.AbsenceStatus;
import it.orbita.workforce.model.AttendanceOrigin;
import it.orbita.workforce.model.AttendanceView;
import it.orbita.workforce.model.EmployeeKind;
import it.orbita.workforce.model.LeaveType;
import it.orbita.workforce.service.AttendanceService;
import it.orbita.workforce.service.WorkedHoursSource;
import it.orbita.workforce.service.impl.WorkCalendarServiceImpl.Schedule;

@Service
@Transactional(readOnly = true)
class AttendanceServiceImpl implements AttendanceService {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);
    private static final Map<LeaveType, String> ABSENCES = labels();

    private final EmployeeRepository employees;
    private final LeaveRepository absences;
    private final WorkCalendarServiceImpl calendars;
    private final List<WorkedHoursSource> sources;

    AttendanceServiceImpl(
            EmployeeRepository employees,
            LeaveRepository absences,
            WorkCalendarServiceImpl calendars,
            List<WorkedHoursSource> sources) {
        this.employees = employees;
        this.absences = absences;
        this.calendars = calendars;
        this.sources = List.copyOf(sources);
    }

    private static Map<LeaveType, String> labels() {
        Map<LeaveType, String> labels = new EnumMap<>(LeaveType.class);
        labels.put(LeaveType.VACATION, "Ferie");
        labels.put(LeaveType.PERMIT, "Permessi");
        labels.put(LeaveType.SICKNESS, "Malattia");
        labels.put(LeaveType.MATERNITY, "Maternità");
        labels.put(LeaveType.UNPAID, "Non retribuite");
        labels.put(LeaveType.OTHER, "Altre assenze");
        return labels;
    }

    @Override
    public List<Attendance> month(LocalDate month) {
        LocalDate first = month.withDayOfMonth(1);
        LocalDate last = first.plusMonths(1).minusDays(1);
        Map<UUID, WorkedMonth> worked = new HashMap<>();
        sources.forEach(source -> source.workedHours(first).forEach(worked::putIfAbsent));
        List<Attendance> result = new ArrayList<>();
        for (Employee person : employees.findAllByOrderByLastNameAscFirstNameAsc()) {
            Schedule schedule = calendars.of(person.getId());
            boolean employed = person.getKind() == EmployeeKind.EMPLOYEE
                    && schedule.contracts().stream().anyMatch(contract -> contract.overlaps(first, last));
            if (employed) {
                result.add(attendance(person, schedule, worked.get(person.getId()), first, last));
            }
        }
        return result;
    }

    private Attendance attendance(
            Employee person, Schedule schedule, @Nullable WorkedMonth worked, LocalDate first, LocalDate last) {
        AttendanceOrigin origin = worked == null
                ? AttendanceOrigin.CALENDAR
                : worked.approved() ? AttendanceOrigin.APPROVED : AttendanceOrigin.WAITING;
        List<Leave> away = absences.findByEmployeeIdOrderByStartsOnDesc(person.getId()).stream()
                .filter(absence -> absence.getStatus() == AbsenceStatus.APPROVED)
                .toList();
        List<AttendanceDay> days = first.datesUntil(last.plusDays(1))
                .map(day -> {
                    boolean employed = schedule.contractOn(day).isPresent();
                    BigDecimal expected = employed ? schedule.hoursOn(day) : BigDecimal.ZERO;
                    Map<LeaveType, BigDecimal> absent = new EnumMap<>(LeaveType.class);
                    away.stream()
                            .filter(absence -> employed && absence.covers(day))
                            .forEach(absence ->
                                    absent.merge(absence.getType(), schedule.absenceOn(absence, day), BigDecimal::add));
                    absent.values().removeIf(hours -> hours.signum() == 0);
                    BigDecimal present = expected.subtract(
                                    absent.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add))
                            .max(BigDecimal.ZERO);
                    if (origin == AttendanceOrigin.APPROVED && worked != null) {
                        present = worked.hours().getOrDefault(day, BigDecimal.ZERO);
                    }
                    return new AttendanceDay(
                            day,
                            expected,
                            present,
                            absent,
                            schedule.calendar().holidayOn(day).orElse(null),
                            employed,
                            absent.containsKey(LeaveType.SICKNESS) ? sicknessDay(away, day) : 0);
                })
                .toList();
        return new Attendance(person.getId(), person.fullName(), person.getTaxCode(), origin, days);
    }

    /** Quale giorno di malattia e', da 1: periodi attaccati contano come uno solo. */
    private static int sicknessDay(List<Leave> away, LocalDate day) {
        LocalDate start = day;
        boolean moved = true;
        while (moved) {
            LocalDate from = start;
            LocalDate earlier = away.stream()
                    .filter(leave -> leave.getType() == LeaveType.SICKNESS)
                    .filter(leave -> leave.covers(from) || leave.getEndsOn().equals(from.minusDays(1)))
                    .map(Leave::getStartsOn)
                    .min(LocalDate::compareTo)
                    .orElse(from);
            moved = earlier.isBefore(from);
            start = earlier.isBefore(from) ? earlier : from;
        }
        return (int) ChronoUnit.DAYS.between(start, day) + 1;
    }

    @Override
    public DataTable table(LocalDate month, AttendanceView view) {
        List<Attendance> people = month(month);
        return switch (view) {
            case TOTALS -> totals(month, people);
            case DAYS -> days(month, people);
        };
    }

    @Override
    public TableFile export(LocalDate month, AttendanceView view, TableFormat format) {
        String name = (view == AttendanceView.TOTALS ? "presenze-" : "presenze-giornaliere-") + YearMonth.from(month)
                + "." + format.extension();
        return new TableFile(name, format.mediaType(), TableWriter.write(table(month, view), format));
    }

    private static DataTable totals(LocalDate month, List<Attendance> people) {
        TableBuilder table = new TableBuilder("Ore e assenze per le paghe", MONTH.format(month))
                .text("Persona")
                .text("Codice fiscale")
                .hours("Ore previste")
                .hours("Ore lavorate")
                .hours("Oltre l'orario");
        ABSENCES.values().forEach(table::hours);
        table.hours("Non giustificate").text("Ore lavorate prese da");
        for (Attendance person : people) {
            List<@Nullable Object> row = new ArrayList<>();
            row.add(person.name());
            row.add(person.taxCode());
            row.addAll(numbers(List.of(person)));
            row.add(origin(person.origin()));
            table.row(row.toArray());
        }
        List<@Nullable Object> sum = new ArrayList<>();
        sum.add("Totale");
        sum.add(null);
        sum.addAll(numbers(people));
        sum.add(null);
        table.totals(sum.toArray());
        notes(table, people);
        return table.build();
    }

    private static List<BigDecimal> numbers(List<Attendance> people) {
        List<BigDecimal> numbers = new ArrayList<>(List.of(
                sum(people, person -> person.total(AttendanceDay::expected)),
                sum(people, person -> person.total(AttendanceDay::worked)),
                sum(people, person -> person.total(AttendanceDay::extra))));
        ABSENCES.keySet().forEach(type -> numbers.add(sum(people, person -> person.absent(type))));
        numbers.add(sum(people, person -> person.total(AttendanceDay::missing)));
        return numbers;
    }

    private static BigDecimal sum(List<Attendance> people, Function<Attendance, BigDecimal> value) {
        return people.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static DataTable days(LocalDate month, List<Attendance> people) {
        TableBuilder table = new TableBuilder("Ore e assenze giorno per giorno", MONTH.format(month))
                .text("Persona")
                .text("Codice fiscale")
                .date("Giorno")
                .hours("Ore previste")
                .hours("Ore lavorate")
                .hours("Oltre l'orario")
                .hours("Assenza")
                .text("Motivo")
                .text("Festa");
        for (Attendance person : people) {
            for (AttendanceDay day : person.days()) {
                if (!day.employed()) {
                    continue;
                }
                String reason =
                        day.absences().keySet().stream().map(ABSENCES::get).collect(Collectors.joining(", "));
                table.row(
                        person.name(),
                        person.taxCode(),
                        day.day(),
                        day.expected(),
                        day.worked(),
                        day.extra(),
                        day.absent(),
                        reason.isEmpty() ? null : reason,
                        day.holiday());
            }
        }
        notes(table, people);
        return table.build();
    }

    private static void notes(TableBuilder table, List<Attendance> people) {
        String waiting = people.stream()
                .filter(person -> person.origin() == AttendanceOrigin.WAITING)
                .map(Attendance::name)
                .collect(Collectors.joining(", "));
        if (!waiting.isEmpty()) {
            table.note("Ore ancora da approvare, sostituite da quelle del calendario: " + waiting + ".");
        }
        table.note("Dal calendario: chi non scrive le ore risulta presente nei giorni di lavoro, tolte le assenze.");
    }

    private static String origin(AttendanceOrigin origin) {
        return switch (origin) {
            case APPROVED -> "Ore approvate";
            case WAITING -> "Calendario (ore da approvare)";
            case CALENDAR -> "Calendario";
        };
    }
}
