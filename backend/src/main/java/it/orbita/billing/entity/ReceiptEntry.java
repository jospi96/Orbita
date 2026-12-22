package it.orbita.billing.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import it.orbita.billing.model.ReceiptKind;
import it.orbita.shared.entity.TenantScopedEntity;

/** Riga del registro dei corrispettivi, in euro. Non si modifica: gli storni sono righe negative. */
@Entity
@Table(name = "billing_receipt")
public class ReceiptEntry extends TenantScopedEntity {

    @Column(name = "source_key", nullable = false, updatable = false, length = 60)
    private String sourceKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private ReceiptKind kind;

    @Column(name = "receipt_date", nullable = false, updatable = false)
    private LocalDate date;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "order_number", nullable = false, updatable = false, length = 20)
    private String orderNumber;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @ElementCollection
    @CollectionTable(name = "billing_receipt_vat", joinColumns = @JoinColumn(name = "receipt_id"))
    @OrderColumn(name = "position")
    private List<VatSummary> vatSummary = new ArrayList<>();

    protected ReceiptEntry() {}

    public ReceiptEntry(
            String sourceKey,
            ReceiptKind kind,
            LocalDate date,
            UUID orderId,
            String orderNumber,
            List<VatSummary> vat) {
        this.sourceKey = sourceKey;
        this.kind = kind;
        this.date = date;
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.vatSummary.addAll(vat);
        this.total = vat.stream().map(VatSummary::getGross).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public ReceiptKind getKind() {
        return kind;
    }

    public LocalDate getDate() {
        return date;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public List<VatSummary> getVatSummary() {
        return List.copyOf(vatSummary);
    }
}
