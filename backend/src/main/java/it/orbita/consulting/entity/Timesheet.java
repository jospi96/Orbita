package it.orbita.consulting.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.model.TimesheetStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.util.Strings;

/** Ore di una persona in un mese: si mandano e si approvano tutte insieme. */
@Entity
@Table(name = "consulting_timesheet")
public class Timesheet extends TenantScopedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    /** Primo giorno del mese. */
    @Column(name = "month_on", nullable = false, updatable = false)
    private LocalDate month;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TimesheetStatus status = TimesheetStatus.DRAFT;

    @Column(name = "submitted_at")
    private @Nullable Instant submittedAt;

    @Column(name = "decided_by", length = 150)
    private @Nullable String decidedBy;

    @Column(name = "decided_at")
    private @Nullable Instant decidedAt;

    @Column(length = 500)
    private @Nullable String reason;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "timesheet_id", nullable = false)
    private List<TimeEntry> entries = new ArrayList<>();

    protected Timesheet() {}

    public Timesheet(UUID employeeId, LocalDate month) {
        this.employeeId = employeeId;
        this.month = month.withDayOfMonth(1);
    }

    /** Sostituisce tutte le ore del mese. */
    public void write(Map<TimeEntry.Slot, BigDecimal> hours) {
        requireEditable();
        Map<TimeEntry.Slot, BigDecimal> left = new HashMap<>(hours);
        entries.removeIf(entry -> !left.containsKey(entry.slot()));
        entries.forEach(entry -> entry.setHours(left.remove(entry.slot())));
        left.forEach((slot, amount) -> entries.add(new TimeEntry(slot, amount)));
    }

    public void submit(Instant now) {
        requireEditable();
        status = TimesheetStatus.SUBMITTED;
        submittedAt = now;
        decidedBy = null;
        decidedAt = null;
        reason = null;
    }

    /** Chi le ha mandate ci ripensa prima della risposta. */
    public void withdraw() {
        require(TimesheetStatus.SUBMITTED, "Le ore non sono in attesa di approvazione");
        status = TimesheetStatus.DRAFT;
        submittedAt = null;
    }

    public void approve(String by, Instant now) {
        require(TimesheetStatus.SUBMITTED, "Le ore non sono in attesa di approvazione");
        decide(TimesheetStatus.APPROVED, by, null, now);
    }

    /** Rimanda indietro ore in attesa, o gia' approvate e da correggere. */
    public void reject(String by, @Nullable String why, Instant now) {
        if (status.editable()) {
            throw new InvalidStateException(
                    ConsultingErrorCode.TIMESHEET_STATE, "Le ore sono gia' aperte per essere corrette");
        }
        decide(TimesheetStatus.REJECTED, by, why, now);
    }

    private void decide(TimesheetStatus outcome, String by, @Nullable String why, Instant now) {
        status = outcome;
        decidedBy = by;
        decidedAt = now;
        reason = Strings.trimToNull(why);
    }

    private void requireEditable() {
        if (!status.editable()) {
            throw new InvalidStateException(
                    ConsultingErrorCode.TIMESHEET_STATE, "Le ore di questo mese sono gia' state mandate");
        }
    }

    private void require(TimesheetStatus expected, String message) {
        if (status != expected) {
            throw new InvalidStateException(ConsultingErrorCode.TIMESHEET_STATE, message);
        }
    }

    public BigDecimal total() {
        return entries.stream().map(TimeEntry::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public LocalDate getMonth() {
        return month;
    }

    public TimesheetStatus getStatus() {
        return status;
    }

    public @Nullable Instant getSubmittedAt() {
        return submittedAt;
    }

    public @Nullable String getDecidedBy() {
        return decidedBy;
    }

    public @Nullable String getReason() {
        return reason;
    }

    public List<TimeEntry> getEntries() {
        return List.copyOf(entries);
    }
}
