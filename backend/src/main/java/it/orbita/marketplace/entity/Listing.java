package it.orbita.marketplace.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.marketplace.model.ListingStatus;
import it.orbita.shared.entity.TenantScopedEntity;

/** Annuncio di una variante su un canale, con l'ultima situazione mandata. */
@Entity
@Table(name = "marketplace_listing")
public class Listing extends TenantScopedEntity {

    private static final int MAX_ERROR = 500;
    private static final int MAX_TITLE = 255;

    @Column(name = "channel_id", nullable = false, updatable = false)
    private UUID channelId;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    /** Non cambia piu', anche se cambia il codice della variante: e' il legame con il canale. */
    @Column(nullable = false, length = 40, updatable = false)
    private String sku;

    @Column(nullable = false, length = MAX_TITLE)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ListingStatus status = ListingStatus.PENDING;

    @Column(name = "external_id", length = 100)
    private @Nullable String externalId;

    @Column(name = "external_offer_id", length = 100)
    private @Nullable String externalOfferId;

    private @Nullable Integer quantity;

    @Column(precision = 12, scale = 2)
    private @Nullable BigDecimal price;

    @Column(length = 64)
    private @Nullable String fingerprint;

    @Column(length = MAX_ERROR)
    private @Nullable String error;

    @Column(name = "synced_at")
    private @Nullable Instant syncedAt;

    protected Listing() {}

    public Listing(UUID channelId, UUID variantId, String sku, String title) {
        this.channelId = channelId;
        this.variantId = variantId;
        this.sku = sku;
        rename(title);
    }

    public final void rename(String title) {
        this.title = title.length() > MAX_TITLE ? title.substring(0, MAX_TITLE) : title;
    }

    public void published(@Nullable String externalId, @Nullable String externalOfferId, String fingerprint) {
        this.externalId = externalId;
        this.externalOfferId = externalOfferId;
        this.fingerprint = fingerprint;
        this.status = ListingStatus.PUBLISHED;
        this.error = null;
    }

    public void offered(int quantity, BigDecimal price, Instant now) {
        this.quantity = quantity;
        this.price = price;
        this.syncedAt = now;
    }

    /** {@code fingerprint} e' la scheda rifiutata: finche' non cambia si riprova con calma. */
    public void failed(String error, String fingerprint, Instant now) {
        this.status = ListingStatus.ERROR;
        this.error = error.length() > MAX_ERROR ? error.substring(0, MAX_ERROR) : error;
        this.fingerprint = fingerprint;
        this.syncedAt = now;
    }

    public boolean isOnline() {
        return externalId != null;
    }

    public boolean offers(int quantity, BigDecimal price) {
        return this.quantity != null
                && this.quantity == quantity
                && this.price != null
                && this.price.compareTo(price) == 0;
    }

    public UUID getChannelId() {
        return channelId;
    }

    public UUID getVariantId() {
        return variantId;
    }

    public String getSku() {
        return sku;
    }

    public String getTitle() {
        return title;
    }

    public ListingStatus getStatus() {
        return status;
    }

    public @Nullable String getExternalId() {
        return externalId;
    }

    public @Nullable String getExternalOfferId() {
        return externalOfferId;
    }

    public @Nullable Integer getQuantity() {
        return quantity;
    }

    public @Nullable BigDecimal getPrice() {
        return price;
    }

    public @Nullable String getFingerprint() {
        return fingerprint;
    }

    public @Nullable String getError() {
        return error;
    }

    public @Nullable Instant getSyncedAt() {
        return syncedAt;
    }
}
