package it.orbita.workforce.entity;

import java.time.LocalDate;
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
import it.orbita.workforce.model.ReturnOutcome;

/** Dotazione in uso a una persona, dalla consegna alla restituzione. */
@Entity
@Table(name = "workforce_equipment")
public class AssignedEquipment extends TenantScopedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @Column(name = "request_id", updatable = false)
    private @Nullable UUID requestId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EquipmentKind kind;

    @Column(name = "variant_id")
    private @Nullable UUID variantId;

    @Column(name = "license_id")
    private @Nullable UUID licenseId;

    @Column(nullable = false, length = 300)
    private String name;

    @Column(length = 100)
    private @Nullable String serial;

    /** Magazzino da cui e' uscito e in cui rientra; nullo se la giacenza non e' seguita. */
    @Column(name = "warehouse_id")
    private @Nullable UUID warehouseId;

    /** Riferimento nei movimenti di magazzino. */
    @Column(nullable = false, length = 100)
    private String reference;

    @Column(length = 500)
    private @Nullable String note;

    @Column(name = "assigned_on", nullable = false)
    private LocalDate assignedOn;

    @Column(name = "assigned_by", nullable = false, length = 150)
    private String assignedBy;

    /** Quando la persona ha confermato di averla ricevuta. */
    @Column(name = "confirmed_on")
    private @Nullable LocalDate confirmedOn;

    @Column(name = "returned_on")
    private @Nullable LocalDate returnedOn;

    @Column(name = "returned_to", length = 150)
    private @Nullable String returnedTo;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private @Nullable ReturnOutcome outcome;

    @Column(name = "return_note", length = 500)
    private @Nullable String returnNote;

    protected AssignedEquipment() {}

    public AssignedEquipment(UUID employeeId, @Nullable UUID requestId, String reference, Piece piece) {
        this.employeeId = employeeId;
        this.requestId = requestId;
        this.reference = reference;
        this.kind = piece.kind();
        this.variantId = piece.variantId();
        this.licenseId = piece.licenseId();
        this.name = Strings.requireText(piece.name(), "Cosa consegni");
        this.serial = Strings.trimToNull(piece.serial());
        this.warehouseId = piece.warehouseId();
    }

    /** L'oggetto consegnato. */
    public record Piece(
            EquipmentKind kind,
            @Nullable UUID variantId,
            @Nullable UUID licenseId,
            String name,
            @Nullable String serial,
            @Nullable UUID warehouseId) {}

    public void handedOver(LocalDate day, String by, @Nullable String remark) {
        assignedOn = day;
        assignedBy = by;
        note = Strings.trimToNull(remark);
    }

    public void confirm(LocalDate day) {
        requireInUse();
        if (confirmedOn == null) {
            confirmedOn = day;
        }
    }

    public void giveBack(ReturnOutcome how, LocalDate day, String by, @Nullable String remark) {
        requireInUse();
        outcome = how;
        returnedOn = day;
        returnedTo = by;
        returnNote = Strings.trimToNull(remark);
    }

    private void requireInUse() {
        if (returnedOn != null) {
            throw new InvalidStateException(
                    WorkforceErrorCode.EQUIPMENT_RETURNED, "La dotazione risulta gia' restituita");
        }
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public @Nullable UUID getRequestId() {
        return requestId;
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

    public @Nullable String getSerial() {
        return serial;
    }

    public @Nullable UUID getWarehouseId() {
        return warehouseId;
    }

    public String getReference() {
        return reference;
    }

    public @Nullable String getNote() {
        return note;
    }

    public LocalDate getAssignedOn() {
        return assignedOn;
    }

    public String getAssignedBy() {
        return assignedBy;
    }

    public @Nullable LocalDate getConfirmedOn() {
        return confirmedOn;
    }

    public @Nullable LocalDate getReturnedOn() {
        return returnedOn;
    }

    public @Nullable String getReturnedTo() {
        return returnedTo;
    }

    public @Nullable ReturnOutcome getOutcome() {
        return outcome;
    }

    public @Nullable String getReturnNote() {
        return returnNote;
    }
}
