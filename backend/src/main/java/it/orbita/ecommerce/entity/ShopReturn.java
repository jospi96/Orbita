package it.orbita.ecommerce.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.ReturnStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.util.Strings;

/** Reso di una parte o di tutto un ordine, chiesto dal cliente e approvato dall'azienda. */
@Entity
@Table(name = "shop_return")
public class ShopReturn extends TenantScopedEntity {

    @Column(nullable = false, length = 20, updatable = false)
    private String number;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReturnStatus status = ReturnStatus.REQUESTED;

    @Column(nullable = false, length = 200)
    private String reason;

    @Column(name = "customer_note", length = 1000)
    private @Nullable String customerNote;

    /** Risposta dell'azienda, visibile al cliente. */
    @Column(name = "company_note", length = 1000)
    private @Nullable String companyNote;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(name = "decided_at")
    private @Nullable Instant decidedAt;

    @Column(name = "received_at")
    private @Nullable Instant receivedAt;

    @Column(name = "refunded_at")
    private @Nullable Instant refundedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_return_line", joinColumns = @JoinColumn(name = "return_id"))
    @OrderColumn(name = "position")
    private List<ReturnLine> lines = new ArrayList<>();

    protected ShopReturn() {}

    public ShopReturn(
            String number,
            UUID orderId,
            String reason,
            @Nullable String customerNote,
            List<ReturnLine> lines,
            Instant now) {
        this.number = number;
        this.orderId = orderId;
        this.reason = Strings.requireText(reason, "Motivo del reso");
        this.customerNote = customerNote;
        this.lines.addAll(lines);
        this.requestedAt = now;
    }

    public void approve(@Nullable String note, Instant now) {
        decide(ReturnStatus.APPROVED, note, now);
    }

    public void reject(@Nullable String note, Instant now) {
        decide(ReturnStatus.REJECTED, note, now);
    }

    private void decide(ReturnStatus decision, @Nullable String note, Instant now) {
        require(ReturnStatus.REQUESTED);
        this.status = decision;
        this.companyNote = note;
        this.decidedAt = now;
    }

    /** Merce rientrata; {@code restock} dice, per posizione nel reso, quanti pezzi tornano vendibili. */
    public void receive(Map<Integer, Integer> restock, Instant now) {
        require(ReturnStatus.APPROVED);
        for (int i = 0; i < lines.size(); i++) {
            lines.get(i).restock(restock.getOrDefault(i, lines.get(i).getQuantity()));
        }
        this.status = ReturnStatus.RECEIVED;
        this.receivedAt = now;
    }

    public void markRefunded(Instant now) {
        require(ReturnStatus.RECEIVED);
        this.status = ReturnStatus.REFUNDED;
        this.refundedAt = now;
    }

    public void require(ReturnStatus expected) {
        if (status != expected) {
            throw new InvalidStateException(
                    EcommerceErrorCode.RETURN_STATE, "Il reso " + number + " non e' piu' in questo stato");
        }
    }

    public String getNumber() {
        return number;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public ReturnStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public @Nullable String getCustomerNote() {
        return customerNote;
    }

    public @Nullable String getCompanyNote() {
        return companyNote;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public @Nullable Instant getDecidedAt() {
        return decidedAt;
    }

    public @Nullable Instant getReceivedAt() {
        return receivedAt;
    }

    public @Nullable Instant getRefundedAt() {
        return refundedAt;
    }

    public List<ReturnLine> getLines() {
        return List.copyOf(lines);
    }
}
