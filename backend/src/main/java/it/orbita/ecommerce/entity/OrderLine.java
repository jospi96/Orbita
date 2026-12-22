package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** Riga d'ordine con descrizione, prezzi (nella valuta dell'ordine, IVA inclusa) e aliquota del momento. */
@Embeddable
public class OrderLine {

    /** Nullo per le righe libere dei preventivi: articoli che non sono in catalogo. */
    @Column(name = "variant_id")
    private @Nullable UUID variantId;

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

    /** Riga libera che, pagato l'ordine, diventa un articolo da ordinare. */
    @Column(name = "to_order", nullable = false)
    private boolean toOrder;

    /** Costo in euro di un pezzo, se l'azienda l'ha scritto sul preventivo; serve ai margini. */
    @Column(name = "unit_cost", precision = 12, scale = 4)
    private @Nullable BigDecimal unitCost;

    protected OrderLine() {}

    public OrderLine(
            @Nullable UUID variantId,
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

    /** Riga di un preventivo con quello che serve al magazzino e ai margini. */
    public OrderLine asQuoted(boolean needsOrder, @Nullable BigDecimal cost) {
        OrderLine line = new OrderLine(
                variantId, productCode, variantCode, title, label, quantity, unitPrice, lineTotal, vatRate);
        line.toOrder = needsOrder;
        line.unitCost = cost;
        return line;
    }

    public boolean isToOrder() {
        return toOrder;
    }

    public @Nullable BigDecimal getUnitCost() {
        return unitCost;
    }

    public @Nullable UUID getVariantId() {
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
