package it.orbita.marketplace.entity;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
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

/** Cosa pubblica l'azienda su un canale. Le credenziali stanno nell'estensione con lo stesso codice. */
@Entity
@Table(name = "marketplace_channel")
public class ChannelSetup extends TenantScopedEntity {

    private static final int MAX_ERROR = 500;

    @Column(nullable = false, length = 60, updatable = false)
    private String code;

    /** Insegna che da' lingua, prezzi e link; nullo finche' non si sceglie. */
    @Column(name = "storefront_id")
    private @Nullable UUID storefrontId;

    /** Vero per tutti i prodotti pubblicati, falso solo per quelli scelti. */
    @Column(name = "all_products", nullable = false)
    private boolean allProducts;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "marketplace_channel_product", joinColumns = @JoinColumn(name = "channel_id"))
    @Column(name = "product_id", nullable = false)
    private Set<UUID> productIds = new HashSet<>();

    /** Categoria del canale per ogni categoria del catalogo. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "marketplace_channel_category", joinColumns = @JoinColumn(name = "channel_id"))
    @MapKeyColumn(name = "category_id")
    @Column(name = "external_category", nullable = false, length = 200)
    private Map<UUID, String> categories = new HashMap<>();

    @Column(name = "stock_buffer", nullable = false)
    private int stockBuffer;

    @Column(name = "feed_token", nullable = false, length = 64, unique = true)
    private String feedToken;

    @Column(name = "feed_read_at")
    private @Nullable Instant feedReadAt;

    @Column(name = "sync_requested", nullable = false)
    private boolean syncRequested;

    @Column(name = "last_sync_at")
    private @Nullable Instant lastSyncAt;

    @Column(name = "last_error", length = MAX_ERROR)
    private @Nullable String lastError;

    @Column(name = "sales_from")
    private @Nullable Instant salesFrom;

    @Column(name = "sales_checked_at")
    private @Nullable Instant salesCheckedAt;

    protected ChannelSetup() {}

    public ChannelSetup(String code, String feedToken) {
        this.code = code;
        this.feedToken = feedToken;
    }

    public void update(UUID storefrontId, boolean allProducts, Set<UUID> productIds, int stockBuffer) {
        this.storefrontId = storefrontId;
        this.allProducts = allProducts;
        this.productIds.retainAll(productIds);
        this.productIds.addAll(productIds);
        this.stockBuffer = stockBuffer;
    }

    public void mapCategories(Map<UUID, String> categories) {
        this.categories.keySet().retainAll(categories.keySet());
        this.categories.putAll(categories);
    }

    public void changeFeedToken(String feedToken) {
        this.feedToken = feedToken;
        this.feedReadAt = null;
    }

    public void feedRead(Instant now) {
        this.feedReadAt = now;
    }

    public void requestSync() {
        this.syncRequested = true;
    }

    /** Da questo momento le vendite del canale scaricano il magazzino. */
    public void startSales(Instant now) {
        if (salesFrom == null) {
            this.salesFrom = now;
        }
    }

    public void salesChecked(Instant until) {
        this.salesCheckedAt = until;
    }

    public void synced(@Nullable String error, Instant now) {
        this.syncRequested = false;
        this.lastSyncAt = now;
        this.lastError = error == null || error.length() <= MAX_ERROR ? error : error.substring(0, MAX_ERROR);
    }

    public String getCode() {
        return code;
    }

    public @Nullable UUID getStorefrontId() {
        return storefrontId;
    }

    public boolean isAllProducts() {
        return allProducts;
    }

    public Set<UUID> getProductIds() {
        return Set.copyOf(productIds);
    }

    public Map<UUID, String> getCategories() {
        return Map.copyOf(categories);
    }

    public int getStockBuffer() {
        return stockBuffer;
    }

    public String getFeedToken() {
        return feedToken;
    }

    public @Nullable Instant getFeedReadAt() {
        return feedReadAt;
    }

    public boolean isSyncRequested() {
        return syncRequested;
    }

    public @Nullable Instant getLastSyncAt() {
        return lastSyncAt;
    }

    public @Nullable String getLastError() {
        return lastError;
    }

    public @Nullable Instant getSalesFrom() {
        return salesFrom;
    }

    public @Nullable Instant getSalesCheckedAt() {
        return salesCheckedAt;
    }
}
