package it.orbita.consulting.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.consulting.dao.ClientCompanyRepository;
import it.orbita.consulting.dao.ClientInvoiceRepository;
import it.orbita.consulting.dao.InternalActivityRepository;
import it.orbita.consulting.dao.ProjectRepository;
import it.orbita.consulting.dao.TimesheetRepository;
import it.orbita.consulting.dto.TimeEntryDto;
import it.orbita.consulting.dto.TimesheetRequest;
import it.orbita.consulting.dto.TimesheetResponse;
import it.orbita.consulting.dto.TimesheetSummary;
import it.orbita.consulting.dto.TimesheetWork;
import it.orbita.consulting.entity.ClientCompany;
import it.orbita.consulting.entity.Project;
import it.orbita.consulting.entity.ProjectLine;
import it.orbita.consulting.entity.TimeEntry;
import it.orbita.consulting.entity.Timesheet;
import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.model.ProjectStatus;
import it.orbita.consulting.model.TimesheetStatus;
import it.orbita.consulting.service.TimesheetService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.workforce.dto.DecisionRequest;
import it.orbita.workforce.dto.WorkDay;
import it.orbita.workforce.service.TeamService;

@Service
@Transactional(readOnly = true)
class TimesheetServiceImpl implements TimesheetService {

    private static final ZoneId ZONE = ZoneId.of("Europe/Rome");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);
    private static final String ACTIVITY = "TIMESHEET_CHANGED";
    private static final BigDecimal STEP = new BigDecimal("0.5");
    private static final BigDecimal DAY_LIMIT = new BigDecimal(24);
    private static final int TEAM_HISTORY_MONTHS = 12;

    private final TimesheetRepository timesheets;
    private final ClientInvoiceRepository invoices;
    private final ProjectRepository projects;
    private final ClientCompanyRepository clients;
    private final InternalActivityRepository internalActivities;
    private final ConsultantServiceImpl consultants;
    private final TeamService team;
    private final ActivityLog activities;
    private final Clock clock;

    TimesheetServiceImpl(
            TimesheetRepository timesheets,
            ClientInvoiceRepository invoices,
            ProjectRepository projects,
            ClientCompanyRepository clients,
            InternalActivityRepository internalActivities,
            ConsultantServiceImpl consultants,
            TeamService team,
            ActivityLog activities,
            Clock clock) {
        this.timesheets = timesheets;
        this.invoices = invoices;
        this.projects = projects;
        this.clients = clients;
        this.internalActivities = internalActivities;
        this.consultants = consultants;
        this.team = team;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public TimesheetResponse mine(LocalDate month) {
        return toResponse(ofMonth(month));
    }

    @Override
    @Transactional
    public TimesheetResponse save(LocalDate month, TimesheetRequest request) {
        Timesheet sheet = ofMonth(month);
        sheet.write(check(sheet, request.entries()));
        return toResponse(timesheets.saveAndFlush(sheet));
    }

    @Override
    @Transactional
    public TimesheetResponse submit(LocalDate month) {
        Timesheet sheet = ofMonth(month);
        if (sheet.getMonth().isAfter(LocalDate.now(clock.withZone(ZONE)))) {
            throw invalid("Un mese futuro non si puo' ancora mandare");
        }
        sheet.submit(clock.instant());
        Timesheet saved = timesheets.saveAndFlush(sheet);
        String what = team.me().name() + " ha mandato le ore di " + MONTH.format(sheet.getMonth());
        activities.record(ACTIVITY, what);
        team.notifyApprovers(
                sheet.getEmployeeId(),
                what,
                what + ": " + hours(sheet.total()) + ".\nLe trovi in Orbita, in Approvazioni.");
        return toResponse(saved);
    }

    @Override
    @Transactional
    public TimesheetResponse withdraw(LocalDate month) {
        Timesheet sheet = ofMonth(month);
        sheet.withdraw();
        activities.record(ACTIVITY, team.me().name() + " ha ripreso le ore di " + MONTH.format(sheet.getMonth()));
        return toResponse(sheet);
    }

    @Override
    public List<TimesheetSummary> team() {
        Set<UUID> people = team.approvable();
        if (people.isEmpty()) {
            return List.of();
        }
        Map<UUID, String> names = consultants.names();
        LocalDate since = LocalDate.now(clock.withZone(ZONE)).withDayOfMonth(1).minusMonths(TEAM_HISTORY_MONTHS);
        return timesheets
                .findSent(
                        people,
                        List.of(TimesheetStatus.SUBMITTED, TimesheetStatus.APPROVED),
                        TimesheetStatus.SUBMITTED,
                        since)
                .stream()
                .map(sheet -> new TimesheetSummary(
                        sheet.getId(),
                        names.get(sheet.getEmployeeId()),
                        sheet.getMonth(),
                        sheet.getStatus(),
                        sheet.total(),
                        sheet.getSubmittedAt(),
                        sheet.getDecidedBy()))
                .toList();
    }

    @Override
    public TimesheetResponse get(UUID id) {
        return toResponse(requireOfTeam(id));
    }

    @Override
    @Transactional
    public TimesheetResponse decide(UUID id, DecisionRequest decision) {
        // Bloccate prima di leggerle: chi sta fatturando le stesse ore finisce, o aspetta.
        timesheets.lockById(id);
        Timesheet sheet = requireOfTeam(id);
        String by = CurrentUser.displayName().orElse("Orbita");
        if (decision.approved()) {
            sheet.approve(by, clock.instant());
        } else {
            requireNotInvoiced(sheet);
            sheet.reject(by, decision.reason(), clock.instant());
        }
        String month = MONTH.format(sheet.getMonth());
        String outcome = decision.approved() ? " approvate" : " da correggere";
        activities.record(
                ACTIVITY, "Ore di " + consultants.names().get(sheet.getEmployeeId()) + ", " + month + ":" + outcome);
        String subject = "Ore di " + month + outcome;
        team.notify(
                sheet.getEmployeeId(),
                subject,
                subject + ". Ha risposto " + by + "."
                        + (sheet.getReason() == null ? "" : "\nMotivo: " + sheet.getReason()));
        return toResponse(sheet);
    }

    /** Un'ora fatturata non si modifica piu'. */
    private void requireNotInvoiced(Timesheet sheet) {
        Set<UUID> lines = sheet.getEntries().stream()
                .map(TimeEntry::getProjectLineId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (invoices.invoiced(lines).stream().anyMatch(work -> sheet.getMonth().equals(work.getMonthOn()))) {
            throw new BusinessRuleException(
                    ConsultingErrorCode.ALREADY_INVOICED,
                    "Queste ore sono gia' in una fattura: per correggerle serve prima una nota di credito");
        }
    }

    private Timesheet ofMonth(LocalDate month) {
        UUID me = team.me().id();
        LocalDate first = month.withDayOfMonth(1);
        return timesheets.findByEmployeeIdAndMonth(me, first).orElseGet(() -> new Timesheet(me, first));
    }

    /** Fuori dai mesi mandati il responsabile non vede niente: le bozze sono di chi le scrive. */
    private Timesheet requireOfTeam(UUID id) {
        return timesheets
                .findById(id)
                .filter(sheet -> sheet.getStatus() != TimesheetStatus.DRAFT)
                .filter(sheet -> team.approvable().contains(sheet.getEmployeeId()))
                .orElseThrow(() -> new ResourceNotFoundException("Ore", id));
    }

    private Map<TimeEntry.Slot, BigDecimal> check(Timesheet sheet, List<TimeEntryDto> entries) {
        Map<UUID, TimesheetWork> works =
                works(sheet).stream().collect(Collectors.toMap(TimesheetWork::id, Function.identity()));
        Map<TimeEntry.Slot, BigDecimal> before =
                sheet.getEntries().stream().collect(Collectors.toMap(TimeEntry::slot, TimeEntry::getHours));
        Map<TimeEntry.Slot, BigDecimal> result = new HashMap<>();
        Map<LocalDate, BigDecimal> perDay = new HashMap<>();
        for (TimeEntryDto entry : entries) {
            String day = DAY.format(entry.day());
            if (!entry.day().withDayOfMonth(1).equals(sheet.getMonth())) {
                throw invalid("Il " + day + " non fa parte del mese");
            }
            if (entry.hours().remainder(STEP).signum() != 0) {
                throw invalid("Le ore si scrivono a passi di mezz'ora: controlla il " + day);
            }
            TimesheetWork work = works.get(entry.workId());
            if (work == null) {
                throw invalid("Il " + day + " ci sono ore su un lavoro che non ti e' assegnato");
            }
            TimeEntry.Slot slot = work.project() == null
                    ? new TimeEntry.Slot(entry.day(), null, work.id())
                    : new TimeEntry.Slot(entry.day(), work.id(), null);
            // Le ore scritte quando il lavoro era aperto restano, purche' non cambino.
            boolean same = before.containsKey(slot) && before.get(slot).compareTo(entry.hours()) == 0;
            if (!same && !accepts(work, entry.day())) {
                throw invalid("Il " + day + " \"" + work.name() + "\" e' chiuso o fuori dal suo periodo");
            }
            if (result.put(slot, entry.hours()) != null) {
                throw invalid("Il " + day + " \"" + work.name() + "\" compare due volte");
            }
            if (perDay.merge(entry.day(), entry.hours(), BigDecimal::add).compareTo(DAY_LIMIT) > 0) {
                throw invalid("Il " + day + " supera le 24 ore");
            }
        }
        return result;
    }

    private static boolean accepts(TimesheetWork work, LocalDate day) {
        return work.open()
                && (work.startsOn() == null || !day.isBefore(work.startsOn()))
                && (work.endsOn() == null || !day.isAfter(work.endsOn()));
    }

    /** Righe assegnate nel mese, attivita' interne aperte e tutto cio' che ha gia' delle ore. */
    private List<TimesheetWork> works(Timesheet sheet) {
        Set<UUID> used = sheet.getEntries().stream()
                .map(entry -> Objects.requireNonNullElse(entry.getProjectLineId(), entry.getActivityId()))
                .collect(Collectors.toSet());
        LocalDate first = sheet.getMonth();
        LocalDate last = first.plusMonths(1).minusDays(1);
        Map<UUID, String> companies =
                clients.findAll().stream().collect(Collectors.toMap(ClientCompany::getId, ClientCompany::getName));
        List<TimesheetWork> works = new ArrayList<>();
        for (Project project : projects.findByConsultant(sheet.getEmployeeId())) {
            for (ProjectLine line : project.getLines()) {
                if (!sheet.getEmployeeId().equals(line.getEmployeeId())) {
                    continue;
                }
                TimesheetWork work = toWork(project, line, companies.get(project.getClientId()));
                boolean inMonth = (work.startsOn() == null || !work.startsOn().isAfter(last))
                        && (work.endsOn() == null || !work.endsOn().isBefore(first));
                if (used.contains(line.getId()) || work.open() && inMonth) {
                    works.add(work);
                }
            }
        }
        works.addAll(internalWorks(used));
        return works;
    }

    private List<TimesheetWork> internalWorks(Set<UUID> used) {
        return internalActivities.findAllByOrderByName().stream()
                .filter(activity -> activity.isActive() || used.contains(activity.getId()))
                .map(activity -> new TimesheetWork(
                        activity.getId(), null, null, activity.getName(), null, null, activity.isActive()))
                .toList();
    }

    private static TimesheetWork toWork(Project project, ProjectLine line, String client) {
        return new TimesheetWork(
                line.getId(),
                project.getNumber() + " " + project.getTitle(),
                client,
                line.getDescription(),
                later(project.getStartsOn(), line.getStartsOn()),
                earlier(project.getEndsOn(), line.getEndsOn()),
                project.getStatus() == ProjectStatus.ACTIVE);
    }

    private static @Nullable LocalDate later(@Nullable LocalDate a, @Nullable LocalDate b) {
        if (a == null || b == null) {
            return a == null ? b : a;
        }
        return a.isAfter(b) ? a : b;
    }

    private static @Nullable LocalDate earlier(@Nullable LocalDate a, @Nullable LocalDate b) {
        if (a == null || b == null) {
            return a == null ? b : a;
        }
        return a.isBefore(b) ? a : b;
    }

    private TimesheetResponse toResponse(Timesheet s) {
        LocalDate last = s.getMonth().plusMonths(1).minusDays(1);
        List<WorkDay> days = team.calendar(s.getEmployeeId(), s.getMonth(), last);
        return new TimesheetResponse(
                s.getId(),
                s.getEmployeeId(),
                consultants.names().get(s.getEmployeeId()),
                s.getMonth(),
                s.getStatus(),
                s.getDecidedBy(),
                s.getReason(),
                days,
                works(s),
                s.getEntries().stream()
                        .map(entry -> new TimeEntryDto(
                                entry.getDay(),
                                Objects.requireNonNullElse(entry.getProjectLineId(), entry.getActivityId()),
                                entry.getHours()))
                        .sorted(Comparator.comparing(TimeEntryDto::day))
                        .toList(),
                days.stream()
                        .map(day -> day.hours().subtract(day.absenceHours()))
                        .reduce(BigDecimal.ZERO, BigDecimal::add),
                s.total());
    }

    private static String hours(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',') + " ore";
    }

    private static BusinessRuleException invalid(String message) {
        return new BusinessRuleException(ConsultingErrorCode.INVALID_HOURS, message);
    }
}
