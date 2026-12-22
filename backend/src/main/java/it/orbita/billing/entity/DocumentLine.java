package it.orbita.billing.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** Riga del documento, in euro e senza IVA. */
@Embeddable
public class DocumentLine {

    @Column(length = 35)
    private @Nullable String code;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantity;

    /** Unita' di misura, es. "ore"; nulla per gli articoli. */
    @Column(length = 10)
    private @Nullable String unit;

    /** Numero d'ordine del cliente a cui si riferisce la riga. */
    @Column(name = "purchase_order", length = 100)
    private @Nullable String purchaseOrder;

    @Column(name = "unit_price", nullable = false, precision = 20, scale = 8)
    private BigDecimal unitPrice;

    @Column(name = "line_total", nullable = false, precision = 20, scale = 8)
    private BigDecimal total;

    /** Aliquota applicata, anche estera: lega la riga al suo riepilogo IVA. */
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal rate;

    protected DocumentLine() {}

    public DocumentLine(
            @Nullable String code, String description, int quantity, BigDecimal unitPrice, BigDecimal rate) {
        this(description, BigDecimal.valueOf(quantity), null, unitPrice, rate, null);
        this.code = code;
    }

    /** Riga di una prestazione: la quantita' puo' avere decimali, per esempio 7,5 ore. */
    public DocumentLine(
            String description,
            BigDecimal quantity,
            @Nullable String unit,
            BigDecimal unitPrice,
            BigDecimal rate,
            @Nullable String purchaseOrder) {
        this.description = description;
        this.quantity = quantity;
        this.unit = unit;
        this.purchaseOrder = purchaseOrder;
        this.unitPrice = unitPrice;
        this.total = unitPrice.multiply(quantity);
        this.rate = rate;
    }

    public @Nullable String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public @Nullable String getUnit() {
        return unit;
    }

    public @Nullable String getPurchaseOrder() {
        return purchaseOrder;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public BigDecimal getRate() {
        return rate;
    }
}
