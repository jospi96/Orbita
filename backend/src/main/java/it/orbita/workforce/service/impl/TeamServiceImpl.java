package it.orbita.workforce.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import it.orbita.identity.model.Permission;
import it.orbita.identity.service.UserService;
import it.orbita.notification.dto.HtmlMail;
import it.orbita.notification.service.HtmlMailService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.workforce.dao.EmployeeRepository;
import it.orbita.workforce.dao.LeaveRepository;
import it.orbita.workforce.dto.EmployeeSummary;
import it.orbita.workforce.dto.WorkDay;
import it.orbita.workforce.entity.Employee;
import it.orbita.workforce.entity.Leave;
import it.orbita.workforce.exception.WorkforceErrorCode;
import it.orbita.workforce.model.AbsenceStatus;
import it.orbita.workforce.service.TeamService;
import it.orbita.workforce.service.impl.WorkCalendarServiceImpl.Schedule;

@Service
@Transactional(readOnly = true)
class TeamServiceImpl implements TeamService {

    private final EmployeeRepository employees;
    private final LeaveRepository absences;
    private final WorkCalendarServiceImpl calendars;
    private final UserService users;
    private final HtmlMailService mails;

    TeamServiceImpl(
            EmployeeRepository employees,
            LeaveRepository absences,
            WorkCalendarServiceImpl calendars,
            UserService users,
            HtmlMailService mails) {
        this.employees = employees;
        this.absences = absences;
        this.calendars = calendars;
        this.users = users;
        this.mails = mails;
    }

    @Override
    public EmployeeSummary me() {
        Employee me = requireMe();
        return new EmployeeSummary(me.getId(), me.fullName(), me.getJobTitle(), me.getSkills(), me.isActive());
    }

    Employee requireMe() {
        return findMe().orElseThrow(() -> new BusinessRuleException(
                WorkforceErrorCode.NO_EMPLOYEE_CARD,
                "Il tuo account non e' collegato a una scheda di Gestione personale: chiedi all'amministratore"));
    }

    private Optional<Employee> findMe() {
        return CurrentUser.id()
                .flatMap(id -> employees.findByUserId(id).stream().findFirst());
    }

    @Override
    public Set<UUID> group() {
        return findMe().map(me -> withReports(me.getId())).orElse(Set.of());
    }

    @Override
    public Set<UUID> approvable() {
        Optional<Employee> me = findMe();
        boolean everyone = CurrentUser.hasAuthority(Permission.PERSONNEL_MANAGE.name());
        Set<UUID> people = everyone
                ? employees.findAll().stream().map(Employee::getId).collect(Collectors.toSet())
                : new HashSet<>(group());
        me.filter(self -> !everyone || self.getManagerId() != null).ifPresent(self -> people.remove(self.getId()));
        return people;
    }

    /** Vero se la persona e' chi ha fatto l'accesso e ha un responsabile: non puo' decidere per se stessa. */
    boolean answersToSomeone(UUID employeeId) {
        return findMe().filter(me -> me.getId().equals(employeeId))
                .map(Employee::getManagerId)
                .isPresent();
    }

    private Set<UUID> withReports(UUID root) {
        List<Employee> all = employees.findAll();
        Set<UUID> found = new HashSet<>(Set.of(root));
        Deque<UUID> next = new ArrayDeque<>(found);
        while (!next.isEmpty()) {
            UUID manager = next.pop();
            all.stream()
                    .filter(person -> manager.equals(person.getManagerId()))
                    .map(Employee::getId)
                    .filter(found::add)
                    .forEach(next::push);
        }
        return found;
    }

    @Override
    public List<WorkDay> calendar(UUID employeeId, LocalDate from, LocalDate to) {
        Schedule schedule = calendars.of(employeeId);
        List<Leave> approved = absences.findByEmployeeIdOrderByStartsOnDesc(employeeId).stream()
                .filter(absence -> absence.getStatus() == AbsenceStatus.APPROVED)
                .toList();
        return from.datesUntil(to.plusDays(1))
                .map(day -> {
                    List<Leave> ofDay = approved.stream()
                            .filter(absence -> absence.covers(day))
                            .toList();
                    BigDecimal hours = schedule.hoursOn(day);
                    BigDecimal away = ofDay.stream()
                            .map(absence -> schedule.absenceOn(absence, day))
                            .reduce(BigDecimal.ZERO, BigDecimal::add)
                            .min(hours);
                    return new WorkDay(
                            day,
                            hours,
                            away,
                            away.signum() == 0 ? null : ofDay.getFirst().getType(),
                            schedule.calendar().holidayOn(day).orElse(null));
                })
                .toList();
    }

    @Override
    @Transactional
    public void notifyApprovers(UUID employeeId, String subject, String text) {
        UUID managerId =
                employees.findById(employeeId).map(Employee::getManagerId).orElse(null);
        String manager = managerId == null ? null : emailOf(managerId);
        send(employeeId, manager == null ? users.adminEmails() : List.of(manager), subject, text);
    }

    /** Avvisa per email gli amministratori di qualcosa che riguarda una persona. */
    @Transactional
    void notifyAdmins(UUID employeeId, String subject, String text) {
        send(employeeId, users.adminEmails(), subject, text);
    }

    @Override
    @Transactional
    public void notify(UUID employeeId, String subject, String text) {
        String email = emailOf(employeeId);
        send(employeeId, email == null ? List.of() : List.of(email), subject, text);
    }

    /** L'email della scheda, altrimenti quella dell'account. */
    private @Nullable String emailOf(UUID employeeId) {
        Employee person = employees.findById(employeeId).orElseThrow();
        if (person.getEmail() != null || person.getUserId() == null) {
            return person.getEmail();
        }
        return users.listMembers().stream()
                .filter(member -> member.userId().equals(person.getUserId()))
                .map(member -> member.email())
                .findFirst()
                .orElse(null);
    }

    private void send(UUID reference, Collection<String> recipients, String subject, String text) {
        String html = "<p>" + HtmlUtils.htmlEscape(text, "UTF-8").replace("\n", "<br>") + "</p>";
        recipients.forEach(recipient -> mails.queue(
                new HtmlMail(TenantContext.require(), reference, null, recipient, subject, text, html, null)));
    }
}
