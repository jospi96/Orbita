package it.orbita.inventory.entity;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.model.PurchaseOrderStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.util.Strings;

/** Ordine a un fornitore; la merce si carica nel magazzino di destinazione quando arriva. */
@Entity
@Table(name = "inventory_purchase_order")
public class PurchaseOrder extends TenantScopedEntity {

    @Column(nullable = false, length = 30, updatable = false)
    private String number;

    @Column(name = "supplier_id", nullable = false, updatable = false)
    private UUID supplierId;

    @Column(name = "warehouse_id", nullable = false)
    private UUID warehouseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PurchaseOrderStatus status = PurchaseOrderStatus.DRAFT;

    @Column(name = "expected_on")
    private @Nullable LocalDate expectedOn;

    @Column(length = 1000)
    private @Nullable String note;

    protected PurchaseOrder() {}

    public PurchaseOrder(String number, UUID supplierId, UUID warehouseId) {
        this.number = Strings.requireText(number, "Numero dell'ordine");
        this.supplierId = supplierId;
        this.warehouseId = warehouseId;
    }

    public String getNumber() {
        return number;
    }

    public UUID getSupplierId() {
        return supplierId;
    }

    public UUID getWarehouseId() {
        return warehouseId;
    }

    public PurchaseOrderStatus getStatus() {
        return status;
    }

    public @Nullable LocalDate getExpectedOn() {
        return expectedOn;
    }

    public @Nullable String getNote() {
        return note;
    }

    /** Vero se aspetta ancora merce: conta nelle quantita' in arrivo del riordino. */
    public boolean isOpen() {
        return status == PurchaseOrderStatus.SENT || status == PurchaseOrderStatus.PARTIAL;
    }

    public void edit(UUID warehouseId, @Nullable LocalDate expectedOn, @Nullable String note) {
        requireDraft();
        this.warehouseId = warehouseId;
        this.expectedOn = expectedOn;
        this.note = Strings.trimToNull(note);
    }

    public void requireDraft() {
        if (status != PurchaseOrderStatus.DRAFT) {
            throw new InvalidStateException("L'ordine " + number + " e' gia' stato inviato");
        }
    }

    public void send() {
        requireDraft();
        status = PurchaseOrderStatus.SENT;
    }

    public void cancel() {
        if (status == PurchaseOrderStatus.RECEIVED || status == PurchaseOrderStatus.CANCELLED) {
            throw new InvalidStateException("L'ordine " + number + " non si puo' piu' annullare");
        }
        status = PurchaseOrderStatus.CANCELLED;
    }

    public void requireReceivable() {
        if (!isOpen()) {
            throw new InvalidStateException("L'ordine " + number + " non aspetta merce");
        }
    }

    /** Dopo un carico: completo se tutte le righe sono arrivate. */
    public void received(boolean complete) {
        status = complete ? PurchaseOrderStatus.RECEIVED : PurchaseOrderStatus.PARTIAL;
    }
}
