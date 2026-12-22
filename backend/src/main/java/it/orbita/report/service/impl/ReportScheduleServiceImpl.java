package it.orbita.report.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.notification.dto.FileMail;
import it.orbita.notification.service.FileMailService;
import it.orbita.report.dao.ReportScheduleRepository;
import it.orbita.report.dto.ReportQuery;
import it.orbita.report.dto.ReportScheduleRequest;
import it.orbita.report.dto.ReportScheduleResponse;
import it.orbita.report.entity.ReportSchedule;
import it.orbita.report.model.ReportType;
import it.orbita.report.service.ReportScheduleService;
import it.orbita.report.service.ReportService;
import it.orbita.report.util.ReportPeriod;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.tenancy.TenantStatus;
import it.orbita.shared.tenancy.TenantTransactions;
import it.orbita.tenant.service.TenantService;

@Service
class ReportScheduleServiceImpl implements ReportScheduleService {

    private static final Logger LOG = LoggerFactory.getLogger(ReportScheduleServiceImpl.class);

    private final ReportScheduleRepository schedules;
    private final ReportService reports;
    private final FileMailService mails;
    private final TenantService tenants;
    private final TenantStatus tenantStatus;
    private final TenantTransactions transactions;
    private final ActivityLog activities;
    private final Clock clock;

    ReportScheduleServiceImpl(
            ReportScheduleRepository schedules,
            ReportService reports,
            FileMailService mails,
            TenantService tenants,
            TenantStatus tenantStatus,
            TenantTransactions transactions,
            ActivityLog activities,
            Clock clock) {
        this.schedules = schedules;
        this.reports = reports;
        this.mails = mails;
        this.tenants = tenants;
        this.tenantStatus = tenantStatus;
        this.transactions = transactions;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportScheduleResponse> list() {
        return schedules.findAllByOrderByCreatedAtAsc().stream()
                .map(ReportScheduleServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ReportScheduleResponse create(ReportScheduleRequest request) {
        ReportSchedule schedule = schedules.save(new ReportSchedule(
                request.type(),
                request.format(),
                request.frequency(),
                request.recipients(),
                request.enabled(),
                ReportPeriod.today(clock)));
        record("REPORT_SCHEDULE_CREATED", "creato", schedule);
        return toResponse(schedule);
    }

    @Override
    @Transactional
    public ReportScheduleResponse update(UUID id, ReportScheduleRequest request) {
        ReportSchedule schedule = lock(id);
        schedule.update(
                request.type(),
                request.format(),
                request.frequency(),
                request.recipients(),
                request.enabled(),
                ReportPeriod.today(clock));
        record("REPORT_SCHEDULE_CHANGED", "modificato", schedule);
        return toResponse(schedule);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        ReportSchedule schedule = lock(id);
        schedules.delete(schedule);
        record("REPORT_SCHEDULE_DELETED", "eliminato", schedule);
    }

    private void record(String action, String what, ReportSchedule schedule) {
        activities.record(
                action,
                "Invio del report \"" + schedule.getType().title() + "\" a "
                        + String.join(", ", schedule.getRecipients()) + " " + what);
    }

    @Override
    @Transactional
    public ReportScheduleResponse sendNow(UUID id) {
        ReportSchedule schedule = lock(id);
        send(schedule);
        return toResponse(schedule);
    }

    /** Ogni invio nella sua transazione: un errore non ferma gli altri e si riprova all'ora dopo. */
    @Override
    public int sendDue() {
        LocalDate today = ReportPeriod.today(clock);
        List<Object[]> due = transactions.acrossTenants(() -> schedules.due(today));
        int sent = 0;
        for (Object[] row : due) {
            UUID tenantId = (UUID) row[0];
            UUID id = (UUID) row[1];
            if (!tenantStatus.isActive(tenantId)) {
                continue;
            }
            try {
                if (Boolean.TRUE.equals(transactions.inTenant(tenantId, () -> sendIfDue(id, today)))) {
                    sent++;
                }
            } catch (RuntimeException e) {
                LOG.warn("Report programmato {} non inviato", id, e);
                String reason = Objects.requireNonNullElse(e.getMessage(), "Errore imprevisto");
                transactions.inTenant(tenantId, () -> {
                    schedules.lockById(id).ifPresent(schedule -> schedule.failed(reason));
                    return null;
                });
            }
        }
        return sent;
    }

    private boolean sendIfDue(UUID id, LocalDate today) {
        Optional<ReportSchedule> found = schedules
                .lockById(id)
                .filter(ReportSchedule::isEnabled)
                .filter(schedule -> !schedule.getNextRunOn().isAfter(today));
        found.ifPresent(schedule -> {
            send(schedule);
            schedule.planAfter(today);
        });
        return found.isPresent();
    }

    private void send(ReportSchedule schedule) {
        LocalDate start = schedule.getFrequency().periodStart(ReportPeriod.today(clock));
        LocalDate end = schedule.getFrequency().periodEnd(start);
        TableFile file =
                reports.export(schedule.getType(), new ReportQuery(start, end, null, null), schedule.getFormat());
        UUID tenantId = TenantContext.require();
        String company = tenants.get(tenantId).name();
        String title = schedule.getType().title();
        String when = schedule.getType().scope() == ReportType.Scope.PERIOD
                ? new ReportPeriod(start, end).label()
                : "Situazione al " + ReportPeriod.format(ReportPeriod.today(clock));
        mails.queue(new FileMail(
                tenantId,
                schedule.getId(),
                schedule.getRecipients(),
                title + " - " + company,
                "In allegato il report \"" + title + "\" di " + company + ".\n" + when
                        + ".\n\nLa frequenza e i destinatari si cambiano in Orbita, tra gli invii dei report.",
                file.name(),
                file.mediaType(),
                file.content()));
        schedule.sent(clock.instant());
    }

    private ReportSchedule lock(UUID id) {
        return schedules.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Invio programmato", id));
    }

    private static ReportScheduleResponse toResponse(ReportSchedule schedule) {
        return new ReportScheduleResponse(
                schedule.getId(),
                schedule.getType(),
                schedule.getType().title(),
                schedule.getFormat(),
                schedule.getFrequency(),
                schedule.getRecipients(),
                schedule.isEnabled(),
                schedule.getNextRunOn(),
                schedule.getLastRunAt(),
                schedule.getLastError());
    }
}
