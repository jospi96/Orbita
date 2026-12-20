package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** Riga d'ordine con descrizione, prezzi (nella valuta dell'ordine, IVA inclusa) e aliquota del momento. */
@Embeddable
public class OrderLine {

    @Column(name = "variant_id", nullable = false)
    private UUID variantId;

    @Column(name = "product_code", nullable = false, length = 64)
    private String productCode;

    @Column(name = "variant_code", nullable = false, length = 64)
    private String variantCode;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 200)
    private @Nullable String label;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "line_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal lineTotal;

    @Column(name = "vat_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal vatRate;

    protected OrderLine() {}

    public OrderLine(
            UUID variantId,
            String productCode,
            String variantCode,
            String title,
            @Nullable String label,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal,
            BigDecimal vatRate) {
        this.variantId = variantId;
        this.productCode = productCode;
        this.variantCode = variantCode;
        this.title = title;
        this.label = label;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.lineTotal = lineTotal;
        this.vatRate = vatRate;
    }

    public UUID getVariantId() {
        return variantId;
    }

    public String getProductCode() {
        return productCode;
    }

    public String getVariantCode() {
        return variantCode;
    }

    public String getTitle() {
        return title;
    }

    public @Nullable String getLabel() {
        return label;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public BigDecimal getVatRate() {
        return vatRate;
    }
}
