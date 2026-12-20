package it.orbita.product.entity;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/**
 * Variante vendibile: un valore per ogni attributo del prodotto, con codice, prezzo e codice a
 * barre propri. Il marchio e' copiato dal prodotto per garantire l'unicita' del codice per marchio.
 */
@Entity
@Table(name = "product_variant")
public class ProductVariant extends TenantScopedEntity {

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "brand_id")
    private @Nullable UUID brandId;

    @Column(nullable = false, length = 64)
    private String code;

    @Column(length = 64)
    private @Nullable String barcode;

    /** Prezzo di vendita IVA inclusa, nella valuta base dell'azienda (euro). */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private boolean active = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "product_variant_value", joinColumns = @JoinColumn(name = "variant_id"))
    @Column(name = "attribute_value_id", nullable = false)
    private Set<UUID> valueIds = new LinkedHashSet<>();

    protected ProductVariant() {}

    public ProductVariant(UUID productId, @Nullable UUID brandId, String code, BigDecimal price, Set<UUID> valueIds) {
        this.productId = Objects.requireNonNull(productId, "productId");
        this.brandId = brandId;
        this.valueIds.addAll(valueIds);
        update(code, null, price, true);
    }

    public UUID getProductId() {
        return productId;
    }

    public @Nullable UUID getBrandId() {
        return brandId;
    }

    public String getCode() {
        return code;
    }

    public @Nullable String getBarcode() {
        return barcode;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public boolean isActive() {
        return active;
    }

    public Set<UUID> getValueIds() {
        return Set.copyOf(valueIds);
    }

    public void update(String code, @Nullable String barcode, BigDecimal price, boolean active) {
        Objects.requireNonNull(price, "price");
        if (price.signum() < 0) {
            throw new DomainValidationException("Il prezzo non puo' essere negativo");
        }
        this.code = Strings.requireText(code, "Codice della variante");
        this.barcode = Strings.trimToNull(barcode);
        this.price = price;
        this.active = active;
    }

    /** Segue il marchio del prodotto quando cambia. */
    public void moveToBrand(@Nullable UUID brandId) {
        this.brandId = brandId;
    }
}
