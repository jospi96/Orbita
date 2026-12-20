package it.orbita.ecommerce.entity;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;

/**
 * Carrello, anche di un ospite: si ritrova con il suo {@code token} segreto finche' non scade
 * (60 giorni dall'ultima modifica). Contiene solo varianti e quantita': i prezzi si leggono dal catalogo.
 */
@Entity
@Table(name = "shop_cart")
public class Cart extends TenantScopedEntity {

    public static final Duration LIFETIME = Duration.ofDays(60);
    public static final int MAX_QUANTITY = 99;

    @Column(name = "storefront_id", nullable = false, updatable = false)
    private UUID storefrontId;

    @Column(nullable = false, length = 64, unique = true, updatable = false)
    private String token;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, length = 2)
    private String language;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_cart_line", joinColumns = @JoinColumn(name = "cart_id"))
    @MapKeyColumn(name = "variant_id")
    @Column(name = "quantity", nullable = false)
    private Map<UUID, Integer> lines = new LinkedHashMap<>();

    protected Cart() {}

    public Cart(UUID storefrontId, String token, String currency, String language, Instant now) {
        this.storefrontId = storefrontId;
        this.token = token;
        this.currency = currency;
        this.language = language;
        this.expiresAt = now.plus(LIFETIME);
    }

    public UUID getStorefrontId() {
        return storefrontId;
    }

    public String getToken() {
        return token;
    }

    public String getCurrency() {
        return currency;
    }

    public String getLanguage() {
        return language;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public Map<UUID, Integer> getLines() {
        return new LinkedHashMap<>(lines);
    }

    public void setPreferences(String currency, String language, Instant now) {
        this.currency = currency;
        this.language = language;
        touch(now);
    }

    /** Imposta la quantita' di una variante; zero la toglie dal carrello. */
    public void setQuantity(UUID variantId, int quantity, Instant now) {
        if (quantity < 0 || quantity > MAX_QUANTITY) {
            throw new DomainValidationException("La quantita' va da 0 a " + MAX_QUANTITY);
        }
        if (quantity == 0) {
            lines.remove(variantId);
        } else {
            lines.put(variantId, quantity);
        }
        touch(now);
    }

    private void touch(Instant now) {
        this.expiresAt = now.plus(LIFETIME);
    }
}
