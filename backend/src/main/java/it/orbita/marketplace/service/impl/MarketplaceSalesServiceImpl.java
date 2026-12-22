package it.orbita.marketplace.service.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dto.MarketplaceOrder;
import it.orbita.ecommerce.dto.MarketplaceOrderImport;
import it.orbita.ecommerce.service.MarketplaceOrderService;
import it.orbita.marketplace.channel.ListingChannel;
import it.orbita.marketplace.dao.ListingRepository;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.service.VariantLookupService;
import it.orbita.shared.tenancy.TenantTransactions;

/** Passa gli ordini di un canale all'e-commerce, dopo aver riconosciuto i prodotti venduti. */
@Service
@Transactional(readOnly = true)
class MarketplaceSalesServiceImpl {

    private static final int MAX_FOUND = 50;

    private final ListingRepository listings;
    private final VariantLookupService variants;
    private final MarketplaceOrderService orders;
    private final TenantTransactions transactions;

    MarketplaceSalesServiceImpl(
            ListingRepository listings,
            VariantLookupService variants,
            MarketplaceOrderService orders,
            TenantTransactions transactions) {
        this.listings = listings;
        this.variants = variants;
        this.orders = orders;
        this.transactions = transactions;
    }

    /** Chiamarlo fuori da una transazione: ogni ordine ha la sua. */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void register(UUID tenantId, UUID setupId, UUID storefrontId, ListingChannel channel, MarketplaceOrder order) {
        Map<String, UUID> sold = transactions.inTenant(tenantId, () -> recognize(setupId, order));
        orders.receive(
                tenantId, new MarketplaceOrderImport(storefrontId, channel.code(), channel.displayName(), sold, order));
    }

    private Map<String, UUID> recognize(UUID setupId, MarketplaceOrder order) {
        Map<String, UUID> found = new HashMap<>();
        for (MarketplaceOrder.Line line : order.lines()) {
            String sku = line.sku();
            if (!sku.isBlank() && !found.containsKey(sku)) {
                listings.findByChannelIdAndSku(setupId, sku)
                        .ifPresentOrElse(
                                listing -> found.put(sku, listing.getVariantId()),
                                () -> byCode(sku).forEach(variant -> found.put(sku, variant.id())));
            }
        }
        return found;
    }

    /** Annunci creati a mano sul canale: valgono se usano il codice di una variante. */
    private List<VariantSummary> byCode(String sku) {
        return variants.search(sku, 0, MAX_FOUND).items().stream()
                .filter(variant -> variant.code().equalsIgnoreCase(sku))
                .limit(1)
                .toList();
    }
}
