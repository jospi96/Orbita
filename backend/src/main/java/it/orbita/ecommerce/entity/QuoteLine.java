package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/**
 * Riga di preventivo. Prezzo, sconto e spedizione li decide l'operatore, nella valuta del preventivo
 * e IVA inclusa; la spedizione vale per tutta la riga.
 */
@Embeddable
public class QuoteLine {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** Nullo per le righe libere: articoli che non sono in catalogo. */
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

    @Column(name = "list_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal listPrice;

    @Column(name = "discount_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPercent;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal shipping;

    /** Aliquota italiana; quella di vendita dipende dal paese del cliente. */
    @Column(name = "vat_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal vatRate;

    @Column(nullable = false)
    private boolean physical;

    @Column(name = "to_order", nullable = false)
    private boolean toOrder;

    @Column(name = "unit_cost", precision = 12, scale = 4)
    private @Nullable BigDecimal unitCost;

    protected QuoteLine() {}

    public QuoteLine(Article article, int quantity, Terms terms) {
        this.variantId = article.variantId();
        this.productCode = article.productCode();
        this.variantCode = article.variantCode();
        this.title = article.title();
        this.label = article.label();
        this.vatRate = article.vatRate();
        this.physical = article.physical();
        this.quantity = quantity;
        this.listPrice = terms.listPrice();
        this.discountPercent = terms.discountPercent();
        this.shipping = article.physical() ? terms.shipping() : BigDecimal.ZERO;
        this.toOrder = terms.toOrder() && article.variantId() == null;
        this.unitCost = article.variantId() == null ? terms.unitCost() : null;
    }

    /** Che cosa si vende. */
    public record Article(
            @Nullable UUID variantId,
            String productCode,
            String variantCode,
            String title,
            @Nullable String label,
            BigDecimal vatRate,
            boolean physical) {}

    /** A quali condizioni; {@code toOrder} e {@code unitCost} valgono solo per le righe libere. */
    public record Terms(
            BigDecimal listPrice,
            BigDecimal discountPercent,
            BigDecimal shipping,
            boolean toOrder,
            @Nullable BigDecimal unitCost) {}

    /** Prezzo di un pezzo tolto lo sconto. */
    public BigDecimal getUnitPrice() {
        return listPrice.multiply(HUNDRED.subtract(discountPercent)).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    public BigDecimal getLineTotal() {
        return getUnitPrice().multiply(BigDecimal.valueOf(quantity));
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

    public BigDecimal getListPrice() {
        return listPrice;
    }

    public BigDecimal getDiscountPercent() {
        return discountPercent;
    }

    public BigDecimal getShipping() {
        return shipping;
    }

    public BigDecimal getVatRate() {
        return vatRate;
    }

    public boolean isPhysical() {
        return physical;
    }

    public boolean isToOrder() {
        return toOrder;
    }

    public @Nullable BigDecimal getUnitCost() {
        return unitCost;
    }
}
