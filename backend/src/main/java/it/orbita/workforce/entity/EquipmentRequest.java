package it.orbita.workforce.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.util.Strings;
import it.orbita.workforce.exception.WorkforceErrorCode;
import it.orbita.workforce.model.EquipmentKind;
import it.orbita.workforce.model.EquipmentRequestStatus;
import it.orbita.workforce.model.EquipmentUrgency;

/** Richiesta di un articolo, di una licenza o di qualcosa descritto a parole. */
@Entity
@Table(name = "workforce_equipment_request")
public class EquipmentRequest extends TenantScopedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EquipmentKind kind;

    @Column(name = "variant_id")
    private @Nullable UUID variantId;

    @Column(name = "license_id")
    private @Nullable UUID licenseId;

    /** Nome al momento della richiesta, o la descrizione scritta da chi chiede. */
    @Column(nullable = false, length = 300)
    private String name;

    @Column(nullable = false, length = 1000)
    private String motive;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EquipmentUrgency urgency;

    @Column(name = "estimated_cost", precision = 10, scale = 2)
    private @Nullable BigDecimal estimatedCost;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EquipmentRequestStatus status = EquipmentRequestStatus.PENDING;

    /** Il responsabile che ha detto si', quando e' servito anche l'amministratore. */
    @Column(name = "approved_by", length = 150)
    private @Nullable String approvedBy;

    @Column(name = "decided_by", length = 150)
    private @Nullable String decidedBy;

    @Column(name = "decided_at")
    private @Nullable Instant decidedAt;

    @Column(length = 500)
    private @Nullable String reason;

    /** Prenotazione del pezzo in magazzino. */
    @Column(name = "hold_id")
    private @Nullable UUID holdId;

    /** Dove si trova l'ordine di quello che manca. */
    @Column(name = "supply_note", length = 200)
    private @Nullable String supplyNote;

    protected EquipmentRequest() {}

    public EquipmentRequest(UUID employeeId, Subject subject, String motive, EquipmentUrgency urgency) {
        this.employeeId = employeeId;
        this.kind = subject.kind();
        this.variantId = subject.variantId();
        this.licenseId = subject.licenseId();
        this.name = Strings.requireText(subject.name(), "Cosa ti serve");
        this.estimatedCost = subject.cost();
        this.motive = Strings.requireText(motive, "Motivo");
        this.urgency = urgency;
    }

    /** Che cosa si chiede, con la spesa prevista se si conosce. */
    public record Subject(
            EquipmentKind kind,
            @Nullable UUID variantId,
            @Nullable UUID licenseId,
            String name,
            @Nullable BigDecimal cost) {}

    public void estimate(BigDecimal cost) {
        estimatedCost = cost;
    }

    /** Il responsabile dice si', ma decide l'amministratore. */
    public void escalate(String by) {
        requireStatus(EquipmentRequestStatus.PENDING);
        status = EquipmentRequestStatus.ESCALATED;
        approvedBy = by;
    }

    public void approve(String by, Instant now) {
        requireUndecided();
        decide(EquipmentRequestStatus.APPROVED, by, null, now);
    }

    public void reject(String by, @Nullable String why, Instant now) {
        requireUndecided();
        decide(EquipmentRequestStatus.REJECTED, by, why, now);
    }

    public void cancel(String by, @Nullable String why, Instant now) {
        if (!status.open()) {
            throw closed();
        }
        decide(EquipmentRequestStatus.CANCELLED, by, why, now);
    }

    public void deliver() {
        requireStatus(EquipmentRequestStatus.APPROVED);
        status = EquipmentRequestStatus.DELIVERED;
        holdId = null;
    }

    public void hold(UUID hold) {
        holdId = hold;
        supplyNote = null;
    }

    public void ordered(String where) {
        supplyNote = where;
    }

    /** La prenotazione da rilasciare, se c'era. */
    public Optional<UUID> dropHold() {
        Optional<UUID> dropped = Optional.ofNullable(holdId);
        holdId = null;
        return dropped;
    }

    private void requireUndecided() {
        if (status != EquipmentRequestStatus.PENDING && status != EquipmentRequestStatus.ESCALATED) {
            throw closed();
        }
    }

    private void requireStatus(EquipmentRequestStatus wanted) {
        if (status != wanted) {
            throw closed();
        }
    }

    private static InvalidStateException closed() {
        return new InvalidStateException(
                WorkforceErrorCode.EQUIPMENT_REQUEST_STATE,
                "La richiesta nel frattempo e' cambiata: ricarica la pagina");
    }

    private void decide(EquipmentRequestStatus outcome, String by, @Nullable String why, Instant now) {
        status = outcome;
        decidedBy = by;
        decidedAt = now;
        reason = Strings.trimToNull(why);
    }

    /** Codice breve che lega prenotazione, ordine e movimenti di magazzino alla richiesta. */
    public String reference() {
        return "DOT-" + getId().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public EquipmentKind getKind() {
        return kind;
    }

    public @Nullable UUID getVariantId() {
        return variantId;
    }

    public @Nullable UUID getLicenseId() {
        return licenseId;
    }

    public String getName() {
        return name;
    }

    public String getMotive() {
        return motive;
    }

    public EquipmentUrgency getUrgency() {
        return urgency;
    }

    public @Nullable BigDecimal getEstimatedCost() {
        return estimatedCost;
    }

    public EquipmentRequestStatus getStatus() {
        return status;
    }

    public @Nullable String getApprovedBy() {
        return approvedBy;
    }

    public @Nullable String getDecidedBy() {
        return decidedBy;
    }

    public @Nullable String getReason() {
        return reason;
    }

    public @Nullable UUID getHoldId() {
        return holdId;
    }

    public @Nullable String getSupplyNote() {
        return supplyNote;
    }
}
