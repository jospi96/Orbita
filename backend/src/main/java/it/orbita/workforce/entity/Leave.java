package it.orbita.workforce.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.util.Strings;
import it.orbita.workforce.exception.WorkforceErrorCode;
import it.orbita.workforce.model.AbsenceStatus;
import it.orbita.workforce.model.LeaveType;

/** Assenza chiesta da una persona o registrata dall'azienda: giornate intere, o alcune ore di un giorno. */
@Entity
@Table(name = "workforce_absence")
public class Leave extends TenantScopedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveType type;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    /** Ore di assenza in un solo giorno; nullo = giornate intere. */
    @Column(precision = 4, scale = 2)
    private @Nullable BigDecimal hours;

    /** Numero di protocollo del certificato di malattia. */
    @Column(length = 50)
    private @Nullable String certificate;

    @Column(length = 500)
    private @Nullable String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AbsenceStatus status = AbsenceStatus.PENDING;

    @Column(name = "decided_by", length = 150)
    private @Nullable String decidedBy;

    @Column(name = "decided_at")
    private @Nullable Instant decidedAt;

    @Column(length = 500)
    private @Nullable String reason;

    protected Leave() {}

    public Leave(UUID employeeId, Details details) {
        if (details.endsOn().isBefore(details.startsOn())) {
            throw new DomainValidationException("La fine dell'assenza non puo' precedere l'inizio");
        }
        if (details.hours() != null && !details.startsOn().equals(details.endsOn())) {
            throw new DomainValidationException("Le ore si indicano per un giorno solo");
        }
        this.employeeId = employeeId;
        type = details.type();
        startsOn = details.startsOn();
        endsOn = details.endsOn();
        hours = details.hours();
        certificate = details.type() == LeaveType.SICKNESS ? Strings.trimToNull(details.certificate()) : null;
        // In una malattia una nota libera finirebbe per contenere la diagnosi.
        note = details.type() == LeaveType.SICKNESS ? null : Strings.trimToNull(details.note());
    }

    public record Details(
            LeaveType type,
            LocalDate startsOn,
            LocalDate endsOn,
            @Nullable BigDecimal hours,
            @Nullable String certificate,
            @Nullable String note) {}

    public void approve(String by, Instant now) {
        requirePending();
        decide(AbsenceStatus.APPROVED, by, null, now);
    }

    public void reject(String by, @Nullable String why, Instant now) {
        requirePending();
        decide(AbsenceStatus.REJECTED, by, why, now);
    }

    public void cancel(String by, @Nullable String why, Instant now) {
        if (!status.holdsDays()) {
            throw new InvalidStateException(
                    WorkforceErrorCode.ABSENCE_STATE, "L'assenza e' gia' stata rifiutata o annullata");
        }
        decide(AbsenceStatus.CANCELLED, by, why, now);
    }

    private void requirePending() {
        if (status != AbsenceStatus.PENDING) {
            throw new InvalidStateException(WorkforceErrorCode.ABSENCE_STATE, "La richiesta ha gia' una risposta");
        }
    }

    private void decide(AbsenceStatus outcome, String by, @Nullable String why, Instant now) {
        status = outcome;
        decidedBy = by;
        decidedAt = now;
        reason = Strings.trimToNull(why);
    }

    public boolean covers(LocalDate day) {
        return !day.isBefore(startsOn) && !day.isAfter(endsOn);
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public LeaveType getType() {
        return type;
    }

    public LocalDate getStartsOn() {
        return startsOn;
    }

    public LocalDate getEndsOn() {
        return endsOn;
    }

    public @Nullable BigDecimal getHours() {
        return hours;
    }

    public @Nullable String getCertificate() {
        return certificate;
    }

    public @Nullable String getNote() {
        return note;
    }

    public AbsenceStatus getStatus() {
        return status;
    }

    public @Nullable String getDecidedBy() {
        return decidedBy;
    }

    public @Nullable String getReason() {
        return reason;
    }
}
