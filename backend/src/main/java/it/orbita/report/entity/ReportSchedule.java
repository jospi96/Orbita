package it.orbita.report.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.report.model.ReportFormat;
import it.orbita.report.model.ReportFrequency;
import it.orbita.report.model.ReportType;
import it.orbita.shared.entity.TenantScopedEntity;

/** Report che parte da solo via email ogni giorno, settimana o mese. */
@Entity
@Table(name = "report_schedule")
public class ReportSchedule extends TenantScopedEntity {

    private static final String SEPARATOR = "\n";
    private static final int MAX_ERROR = 500;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_type", nullable = false, length = 30)
    private ReportType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "file_format", nullable = false, length = 10)
    private ReportFormat format;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ReportFrequency frequency;

    /** Indirizzi, uno per riga. */
    @Column(nullable = false, length = 1000)
    private String recipients;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "next_run_on", nullable = false)
    private LocalDate nextRunOn;

    @Column(name = "last_run_at")
    private @Nullable Instant lastRunAt;

    @Column(name = "last_error", length = MAX_ERROR)
    private @Nullable String lastError;

    protected ReportSchedule() {}

    public ReportSchedule(
            ReportType type,
            ReportFormat format,
            ReportFrequency frequency,
            List<String> recipients,
            boolean enabled,
            LocalDate today) {
        this.nextRunOn = today;
        update(type, format, frequency, recipients, enabled, today);
    }

    public final void update(
            ReportType newType,
            ReportFormat newFormat,
            ReportFrequency newFrequency,
            List<String> newRecipients,
            boolean active,
            LocalDate today) {
        // Cambiare i destinatari non deve far saltare un invio; riaccendere non recupera quelli persi.
        if (this.frequency != newFrequency || active && !this.enabled) {
            this.nextRunOn = newFrequency.next(today);
        }
        this.type = newType;
        this.format = newFormat;
        this.frequency = newFrequency;
        this.recipients =
                String.join(SEPARATOR, newRecipients.stream().distinct().toList());
        this.enabled = active;
        this.lastError = null;
    }

    public void sent(Instant now) {
        this.lastRunAt = now;
        this.lastError = null;
    }

    public void planAfter(LocalDate day) {
        this.nextRunOn = frequency.next(day);
    }

    public void failed(String message) {
        this.lastError = message.length() > MAX_ERROR ? message.substring(0, MAX_ERROR) : message;
    }

    public ReportType getType() {
        return type;
    }

    public ReportFormat getFormat() {
        return format;
    }

    public ReportFrequency getFrequency() {
        return frequency;
    }

    public List<String> getRecipients() {
        return List.of(recipients.split(SEPARATOR));
    }

    public boolean isEnabled() {
        return enabled;
    }

    public LocalDate getNextRunOn() {
        return nextRunOn;
    }

    public @Nullable Instant getLastRunAt() {
        return lastRunAt;
    }

    public @Nullable String getLastError() {
        return lastError;
    }
}
