package it.orbita.workforce.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.workforce.dao.EmployeeRepository;
import it.orbita.workforce.dao.LeaveAccountRepository;
import it.orbita.workforce.dao.LeaveRepository;
import it.orbita.workforce.dao.WorkCalendarRepository;
import it.orbita.workforce.dto.AbsenceRequest;
import it.orbita.workforce.dto.AbsenceResponse;
import it.orbita.workforce.dto.DecisionRequest;
import it.orbita.workforce.dto.LeaveAccountRequest;
import it.orbita.workforce.dto.LeaveAccountResponse;
import it.orbita.workforce.dto.LeaveArea;
import it.orbita.workforce.dto.LeaveBalance;
import it.orbita.workforce.dto.LeaveStatements;
import it.orbita.workforce.dto.WorkCalendarDto;
import it.orbita.workforce.entity.Closure;
import it.orbita.workforce.entity.Employee;
import it.orbita.workforce.entity.Leave;
import it.orbita.workforce.entity.LeaveAccount;
import it.orbita.workforce.entity.WorkCalendar;
import it.orbita.workforce.exception.WorkforceErrorCode;
import it.orbita.workforce.model.AbsenceStatus;
import it.orbita.workforce.model.LeaveType;
import it.orbita.workforce.service.AbsenceService;
import it.orbita.workforce.service.impl.WorkCalendarServiceImpl.Schedule;

/** Nel registro attivita' e nelle email non si scrive il motivo: potrebbe essere una malattia. */
@Service
@Transactional(readOnly = true)
class AbsenceServiceImpl implements AbsenceService {

    private static final ZoneId ZONE = ZoneId.of("Europe/Rome");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String ACTIVITY = "ABSENCE_CHANGED";
    private static final int TEAM_HISTORY_MONTHS = 2;
    private static final int MAX_DAYS = 366;

    private final LeaveRepository absences;
    private final EmployeeRepository employees;
    private final LeaveAccountRepository accounts;
    private final WorkCalendarRepository calendarRows;
    private final WorkCalendarServiceImpl calendars;
    private final LeaveBalanceServiceImpl balances;
    private final TeamServiceImpl team;
    private final ActivityLog activities;
    private final Clock clock;

    AbsenceServiceImpl(
            LeaveRepository absences,
            EmployeeRepository employees,
            LeaveAccountRepository accounts,
            WorkCalendarRepository calendarRows,
            WorkCalendarServiceImpl calendars,
            LeaveBalanceServiceImpl balances,
            TeamServiceImpl team,
            ActivityLog activities,
            Clock clock) {
        this.absences = absences;
        this.employees = employees;
        this.accounts = accounts;
        this.calendarRows = calendarRows;
        this.calendars = calendars;
        this.balances = balances;
        this.team = team;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public LeaveArea mine() {
        Employee me = team.requireMe();
        Schedule schedule = calendars.of(me.getId());
        List<Leave> all = absences.findByEmployeeIdOrderByStartsOnDesc(me.getId());
        return new LeaveArea(
                me.fullName(),
                schedule.fullDay(today()),
                balance(LeaveType.VACATION, me.getId(), schedule, all),
                balance(LeaveType.PERMIT, me.getId(), schedule, all),
                all.stream()
                        .map(absence -> toResponse(absence, me, schedule, null))
                        .toList());
    }

    @Override
    @Transactional
    public AbsenceResponse request(AbsenceRequest request) {
        Employee me = team.requireMe();
        Schedule schedule = calendars.of(me.getId());
        Leave absence = add(me, schedule, request);
        boolean sick = absence.getType() == LeaveType.SICKNESS;
        if (sick) {
            absence.approve(me.fullName(), clock.instant());
        }
        String what = me.fullName() + (sick ? " sara' assente " : " chiede di assentarsi ") + period(absence);
        activities.record(ACTIVITY, what);
        team.notifyApprovers(
                me.getId(),
                what,
                what + "."
                        + (sick
                                ? " Non serve approvare: trovi il dettaglio in Orbita, in Approvazioni."
                                : " Puoi rispondere in Orbita, in Approvazioni."));
        return toResponse(absence, me, schedule, null);
    }

    @Override
    @Transactional
    public AbsenceResponse withdraw(UUID id) {
        Employee me = team.requireMe();
        Leave absence = absences.findById(id)
                .filter(found -> found.getEmployeeId().equals(me.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Assenza", id));
        boolean approved = absence.getStatus() == AbsenceStatus.APPROVED;
        if (approved && !absence.getStartsOn().isAfter(today())) {
            throw new InvalidStateException(
                    WorkforceErrorCode.ABSENCE_STATE,
                    "L'assenza e' gia' cominciata: chiedi al responsabile di annullarla");
        }
        absence.cancel(me.fullName(), null, clock.instant());
        String what = me.fullName() + " ha ritirato l'assenza " + period(absence);
        activities.record(ACTIVITY, what);
        if (approved) {
            team.notifyApprovers(me.getId(), what, what + ".");
        }
        return toResponse(absence, me, calendars.of(me.getId()), null);
    }

    @Override
    public List<AbsenceResponse> team() {
        Map<UUID, Employee> people = employees.findAllById(team.approvable()).stream()
                .collect(Collectors.toMap(Employee::getId, Function.identity()));
        if (people.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<Leave>> byPerson = absences
                .findByEmployeeIdInAndEndsOnGreaterThanEqualOrderByStartsOn(
                        people.keySet(), today().minusMonths(TEAM_HISTORY_MONTHS))
                .stream()
                .collect(Collectors.groupingBy(Leave::getEmployeeId));
        return byPerson.entrySet().stream()
                .flatMap(entry -> {
                    Schedule schedule = calendars.of(entry.getKey());
                    return entry.getValue().stream()
                            .map(absence -> toResponse(
                                    absence, people.get(entry.getKey()), schedule, balance(absence, schedule)));
                })
                .sorted((a, b) -> a.startsOn().compareTo(b.startsOn()))
                .toList();
    }

    /** Saldo da mostrare a chi approva: solo per le richieste aperte che lo scalano. */
    private @Nullable LeaveBalance balance(Leave absence, Schedule schedule) {
        LeaveType type = absence.getType();
        if (absence.getStatus() != AbsenceStatus.PENDING || type != LeaveType.VACATION && type != LeaveType.PERMIT) {
            return null;
        }
        UUID employeeId = absence.getEmployeeId();
        return balance(type, employeeId, schedule, absences.findByEmployeeIdOrderByStartsOnDesc(employeeId));
    }

    private @Nullable LeaveBalance balance(LeaveType type, UUID employeeId, Schedule schedule, List<Leave> all) {
        return balances.balance(type, balances.account(employeeId, schedule, today()), schedule, all, today());
    }

    @Override
    @Transactional
    public AbsenceResponse decide(UUID id, DecisionRequest decision) {
        Leave absence = requireOfTeam(id);
        if (decision.approved()) {
            absence.approve(actor(), clock.instant());
        } else {
            absence.reject(actor(), decision.reason(), clock.instant());
        }
        return tell(absence, decision.approved() ? "approvata" : "rifiutata");
    }

    @Override
    @Transactional
    public AbsenceResponse cancel(UUID id) {
        Leave absence = requireOfTeam(id);
        absence.cancel(actor(), null, clock.instant());
        return tell(absence, "annullata");
    }

    private AbsenceResponse tell(Leave absence, String outcome) {
        Employee person = employees.findById(absence.getEmployeeId()).orElseThrow();
        activities.record(ACTIVITY, "Assenza di " + person.fullName() + " " + period(absence) + " " + outcome);
        String subject = "Assenza " + period(absence) + " " + outcome;
        String reason = absence.getReason();
        team.notify(
                person.getId(),
                subject,
                subject + " da " + actor() + "." + (reason == null ? "" : "\nMotivo: " + reason));
        return toResponse(absence, person, calendars.of(person.getId()), null);
    }

    @Override
    @Transactional
    public AbsenceResponse register(UUID employeeId, AbsenceRequest request) {
        Employee person = requireApprovable(employeeId);
        Schedule schedule = calendars.of(employeeId);
        Leave absence = add(person, schedule, request);
        absence.approve(actor(), clock.instant());
        activities.record(ACTIVITY, "Assenza di " + person.fullName() + " " + period(absence) + " registrata");
        return toResponse(absence, person, schedule, null);
    }

    @Override
    public List<LeaveAccountResponse> accounts() {
        return employees.findAllByOrderByLastNameAscFirstNameAsc().stream()
                .filter(Employee::isActive)
                .map(this::toAccount)
                .toList();
    }

    @Override
    @Transactional
    public LeaveAccountResponse updateAccount(UUID employeeId, LeaveAccountRequest request) {
        Employee person =
                employees.findById(employeeId).orElseThrow(() -> new ResourceNotFoundException("Persona", employeeId));
        LeaveAccount account = accounts.findByEmployeeId(employeeId).orElseGet(() -> new LeaveAccount(employeeId));
        account.update(
                request.countedFrom(),
                request.vacationOpening(),
                request.permitOpening(),
                request.vacationYear(),
                request.permitYear());
        accounts.save(account);
        activities.record("LEAVE_ACCOUNT_CHANGED", "Saldo ferie e permessi di " + person.fullName() + " modificato");
        return toAccount(person);
    }

    @Override
    public BigDecimal unusedHours(UUID employeeId, LocalDate lastDay) {
        Schedule schedule = calendars.of(employeeId);
        List<Leave> all = absences.findByEmployeeIdOrderByStartsOnDesc(employeeId);
        LeaveAccount account = balances.account(employeeId, schedule, lastDay);
        LocalDate next = lastDay.withDayOfMonth(1).plusMonths(1);
        return Stream.of(LeaveType.VACATION, LeaveType.PERMIT)
                .map(type -> balances.balance(type, account, schedule, all, next))
                .filter(Objects::nonNull)
                .map(LeaveBalance::available)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public LeaveStatements statements(UUID employeeId, LocalDate monthEnd) {
        Schedule schedule = calendars.of(employeeId);
        List<Leave> all = absences.findByEmployeeIdOrderByStartsOnDesc(employeeId);
        LeaveAccount account = balances.account(employeeId, schedule, monthEnd);
        return new LeaveStatements(
                balances.statement(LeaveType.VACATION, account, schedule, all, monthEnd),
                balances.statement(LeaveType.PERMIT, account, schedule, all, monthEnd));
    }

    @Override
    public WorkCalendarDto workCalendar() {
        return toDto(calendars.company());
    }

    @Override
    @Transactional
    public WorkCalendarDto updateWorkCalendar(WorkCalendarDto request) {
        Set<LocalDate> days = new HashSet<>();
        request.closures().forEach(closure -> {
            if (!days.add(closure.day())) {
                throw invalid("Il " + DAY.format(closure.day()) + " e' indicato due volte");
            }
        });
        WorkCalendar calendar = calendars.company();
        calendar.update(
                request.workDays(),
                request.closures().stream()
                        .sorted((a, b) -> a.day().compareTo(b.day()))
                        .map(closure -> new Closure(closure.day(), closure.name()))
                        .toList());
        activities.record("WORK_CALENDAR_CHANGED", "Calendario di lavoro modificato");
        return toDto(calendarRows.save(calendar));
    }

    private Leave add(Employee person, Schedule schedule, AbsenceRequest request) {
        if (request.startsOn().plusDays(MAX_DAYS).isBefore(request.endsOn())) {
            throw invalid("Un'assenza puo' durare al massimo un anno");
        }
        Leave absence = new Leave(
                person.getId(),
                new Leave.Details(
                        request.type(),
                        request.startsOn(),
                        request.endsOn(),
                        request.hours(),
                        request.certificate(),
                        request.note()));
        if (schedule.absenceSince(absence, null).signum() == 0) {
            throw invalid("In quei giorni non si lavora gia'");
        }
        requireFreeDays(absence, schedule);
        return absences.save(absence);
    }

    /** Due assenze stanno nello stesso giorno solo se sono a ore e insieme non superano la giornata. */
    private void requireFreeDays(Leave absence, Schedule schedule) {
        List<Leave> others = absences.findByEmployeeIdOrderByStartsOnDesc(absence.getEmployeeId()).stream()
                .filter(other -> other.getStatus().holdsDays())
                .filter(other -> !other.getStartsOn().isAfter(absence.getEndsOn())
                        && !other.getEndsOn().isBefore(absence.getStartsOn()))
                .toList();
        if (others.isEmpty()) {
            return;
        }
        boolean hourly = absence.getHours() != null && others.stream().allMatch(other -> other.getHours() != null);
        BigDecimal sum = others.stream()
                .map(other -> schedule.absenceSince(other, null))
                .reduce(schedule.absenceSince(absence, null), BigDecimal::add);
        if (!hourly || sum.compareTo(schedule.fullDay(absence.getStartsOn())) > 0) {
            throw new BusinessRuleException(
                    WorkforceErrorCode.ABSENCE_OVERLAP,
                    "Negli stessi giorni c'e' gia' un'assenza " + period(others.getFirst()));
        }
    }

    private Leave requireOfTeam(UUID id) {
        return absences.findById(id)
                .filter(absence -> team.approvable().contains(absence.getEmployeeId()))
                .orElseThrow(() -> new ResourceNotFoundException("Assenza", id));
    }

    private Employee requireApprovable(UUID employeeId) {
        return employees
                .findById(employeeId)
                .filter(person -> team.approvable().contains(person.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Persona", employeeId));
    }

    private LeaveAccountResponse toAccount(Employee person) {
        Schedule schedule = calendars.of(person.getId());
        LeaveAccount account = balances.account(person.getId(), schedule, today());
        List<Leave> all = absences.findByEmployeeIdOrderByStartsOnDesc(person.getId());
        return new LeaveAccountResponse(
                person.getId(),
                person.fullName(),
                account.getCountedFrom(),
                account.getVacationOpening(),
                account.getPermitOpening(),
                account.getVacationYear(),
                account.getPermitYear(),
                balances.balance(LeaveType.VACATION, account, schedule, all, today()),
                balances.balance(LeaveType.PERMIT, account, schedule, all, today()));
    }

    private static AbsenceResponse toResponse(
            Leave a, Employee person, Schedule schedule, @Nullable LeaveBalance balance) {
        return new AbsenceResponse(
                a.getId(),
                person.getId(),
                person.fullName(),
                a.getType(),
                a.getStartsOn(),
                a.getEndsOn(),
                a.getHours(),
                schedule.absenceSince(a, null),
                a.getCertificate(),
                a.getNote(),
                a.getStatus(),
                a.getDecidedBy(),
                a.getReason(),
                balance);
    }

    private static WorkCalendarDto toDto(WorkCalendar calendar) {
        return new WorkCalendarDto(
                calendar.weekDays(),
                calendar.getClosures().stream()
                        .map(closure -> new WorkCalendarDto.ClosureDto(closure.getDay(), closure.getName()))
                        .toList());
    }

    private static BusinessRuleException invalid(String message) {
        return new BusinessRuleException(WorkforceErrorCode.INVALID_ABSENCE, message);
    }

    private static String period(Leave absence) {
        return absence.getStartsOn().equals(absence.getEndsOn())
                ? "il " + DAY.format(absence.getStartsOn())
                : "dal " + DAY.format(absence.getStartsOn()) + " al " + DAY.format(absence.getEndsOn());
    }

    private static String actor() {
        return CurrentUser.displayName().orElse("Orbita");
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(ZONE));
    }
}
