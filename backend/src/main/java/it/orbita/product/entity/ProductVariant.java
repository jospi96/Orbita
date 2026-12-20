package it.orbita.product.entity;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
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

    /** Una tonnellata: oltre non si spedisce con le tariffe del negozio. */
    public static final int MAX_WEIGHT_GRAMS = 1_000_000;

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

    /** Peso in grammi per calcolare le spedizioni; vuoto se non serve (es. prodotti virtuali). */
    @Column(name = "weight_grams")
    private @Nullable Integer weightGrams;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "product_variant_value", joinColumns = @JoinColumn(name = "variant_id"))
    @Column(name = "attribute_value_id", nullable = false)
    private Set<UUID> valueIds = new LinkedHashSet<>();

    /** Prezzi fissati a mano per valuta (es. USD): vincono sul cambio del giorno. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "product_variant_price", joinColumns = @JoinColumn(name = "variant_id"))
    @MapKeyColumn(name = "currency", length = 3)
    @Column(name = "price", nullable = false, precision = 12, scale = 2)
    private Map<String, BigDecimal> fixedPrices = new LinkedHashMap<>();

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

    public @Nullable Integer getWeightGrams() {
        return weightGrams;
    }

    public void setWeightGrams(@Nullable Integer weightGrams) {
        if (weightGrams != null && (weightGrams < 0 || weightGrams > MAX_WEIGHT_GRAMS)) {
            throw new DomainValidationException("Peso non valido: " + weightGrams);
        }
        this.weightGrams = weightGrams;
    }

    public Map<String, BigDecimal> getFixedPrices() {
        return Map.copyOf(fixedPrices);
    }

    /** Sostituisce i prezzi fissi; le valute sono codici ISO a tre lettere maiuscole. */
    public void replaceFixedPrices(Map<String, BigDecimal> prices) {
        prices.forEach((currency, price) -> {
            if (price == null || price.signum() < 0) {
                throw new DomainValidationException("Il prezzo in " + currency + " non puo' essere negativo");
            }
        });
        fixedPrices.clear();
        fixedPrices.putAll(prices);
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
