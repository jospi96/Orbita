package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.ShippingRateBasis;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/**
 * Tariffa di una zona. Con base peso o importo vale se la misura e' tra {@code minValue} (compreso)
 * e {@code maxValue} (escluso); un estremo vuoto non pone limiti. Importi in euro IVA inclusa.
 */
@Entity
@Table(name = "shop_shipping_rate")
public class ShippingRate extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ShippingRateBasis basis;

    @Column(name = "min_value", precision = 12, scale = 2)
    private @Nullable BigDecimal minValue;

    @Column(name = "max_value", precision = 12, scale = 2)
    private @Nullable BigDecimal maxValue;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    /** Sopra questo totale dei prodotti la spedizione e' gratuita. */
    @Column(name = "free_above", precision = 12, scale = 2)
    private @Nullable BigDecimal freeAbove;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean active = true;

    protected ShippingRate() {}

    public ShippingRate(
            String name,
            ShippingRateBasis basis,
            @Nullable BigDecimal minValue,
            @Nullable BigDecimal maxValue,
            BigDecimal price,
            @Nullable BigDecimal freeAbove,
            int position,
            boolean active) {
        update(name, basis, minValue, maxValue, price, freeAbove, position, active);
    }

    public void update(
            String name,
            ShippingRateBasis basis,
            @Nullable BigDecimal minValue,
            @Nullable BigDecimal maxValue,
            BigDecimal price,
            @Nullable BigDecimal freeAbove,
            int position,
            boolean active) {
        Objects.requireNonNull(basis, "basis");
        Objects.requireNonNull(price, "price");
        if (price.signum() < 0 || (freeAbove != null && freeAbove.signum() < 0)) {
            throw new DomainValidationException("Prezzo e soglia di gratuita' non possono essere negativi");
        }
        if (basis == ShippingRateBasis.FLAT) {
            minValue = null;
            maxValue = null;
        }
        if ((minValue != null && minValue.signum() < 0) || (maxValue != null && maxValue.signum() < 0)) {
            throw new DomainValidationException("Gli estremi della tariffa non possono essere negativi");
        }
        if (minValue != null && maxValue != null && minValue.compareTo(maxValue) >= 0) {
            throw new DomainValidationException("Il minimo della tariffa deve essere minore del massimo");
        }
        this.name = Strings.requireText(name, "Nome della tariffa");
        this.basis = basis;
        this.minValue = minValue;
        this.maxValue = maxValue;
        this.price = price;
        this.freeAbove = freeAbove;
        this.position = position;
        this.active = active;
    }

    /** Vero se la tariffa vale per un ordine con questo peso (grammi) e questo totale prodotti (euro). */
    public boolean applies(int weightGrams, BigDecimal subtotalEuros) {
        if (!active) {
            return false;
        }
        BigDecimal measure = switch (basis) {
            case FLAT -> null;
            case WEIGHT -> BigDecimal.valueOf(weightGrams);
            case AMOUNT -> subtotalEuros;
        };
        if (measure == null) {
            return true;
        }
        return (minValue == null || measure.compareTo(minValue) >= 0)
                && (maxValue == null || measure.compareTo(maxValue) < 0);
    }

    /** Prezzo in euro per questo totale prodotti, zero sopra la soglia di gratuita'. */
    public BigDecimal priceFor(BigDecimal subtotalEuros) {
        return freeAbove != null && subtotalEuros.compareTo(freeAbove) >= 0 ? BigDecimal.ZERO : price;
    }

    public String getName() {
        return name;
    }

    public ShippingRateBasis getBasis() {
        return basis;
    }

    public @Nullable BigDecimal getMinValue() {
        return minValue;
    }

    public @Nullable BigDecimal getMaxValue() {
        return maxValue;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public @Nullable BigDecimal getFreeAbove() {
        return freeAbove;
    }

    public int getPosition() {
        return position;
    }

    public boolean isActive() {
        return active;
    }
}
