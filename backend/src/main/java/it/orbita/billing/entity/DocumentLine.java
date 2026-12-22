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

    @Column(nullable = false)
    private int quantity;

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
        this.code = code;
        this.description = description;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.total = unitPrice.multiply(BigDecimal.valueOf(quantity));
        this.rate = rate;
    }

    public @Nullable String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public int getQuantity() {
        return quantity;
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
