package it.orbita.marketplace.service.impl;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.service.ShopLinkService;
import it.orbita.ecommerce.service.StorefrontAdminService;
import it.orbita.marketplace.channel.CatalogFeed;
import it.orbita.marketplace.dao.ChannelSetupRepository;
import it.orbita.marketplace.entity.ChannelSetup;
import it.orbita.marketplace.service.MarketplaceFeedService;
import it.orbita.product.dto.VariantSummary;
import it.orbita.shared.tenancy.TenantStatus;
import it.orbita.shared.tenancy.TenantTransactions;

@Service
@Transactional(readOnly = true)
class MarketplaceFeedServiceImpl implements MarketplaceFeedService {

    private final ChannelSetupRepository setups;
    private final ChannelRegistryServiceImpl channels;
    private final ChannelCatalogServiceImpl catalog;
    private final StorefrontAdminService storefronts;
    private final ShopLinkService links;
    private final TenantTransactions transactions;
    private final TenantStatus tenantStatus;
    private final Clock clock;

    MarketplaceFeedServiceImpl(
            ChannelSetupRepository setups,
            ChannelRegistryServiceImpl channels,
            ChannelCatalogServiceImpl catalog,
            StorefrontAdminService storefronts,
            ShopLinkService links,
            TenantTransactions transactions,
            TenantStatus tenantStatus,
            Clock clock) {
        this.setups = setups;
        this.channels = channels;
        this.catalog = catalog;
        this.storefronts = storefronts;
        this.links = links;
        this.transactions = transactions;
        this.tenantStatus = tenantStatus;
        this.clock = clock;
    }

    /** L'indirizzo non dice l'azienda: la si ricava dal segreto, poi si lavora nei suoi dati. */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Optional<String> feed(String token) {
        Optional<UUID> owner = transactions
                .acrossTenants(() -> setups.findByFeedToken(token).map(ChannelSetup::getTenantId))
                .filter(tenantStatus::isActive);
        return owner.flatMap(tenantId -> transactions.inTenant(tenantId, () -> render(token)));
    }

    private Optional<String> render(String token) {
        ChannelSetup setup = setups.findByFeedToken(token).orElseThrow();
        UUID storefrontId = setup.getStorefrontId();
        if (storefrontId == null
                || channels.configuration(setup.getCode()).isEmpty()
                || !(channels.get(setup.getCode()) instanceof CatalogFeed feed)) {
            return Optional.empty();
        }
        setup.feedRead(clock.instant());
        return Optional.of(feed.render(
                storefronts.get(storefrontId).name(),
                links.root(storefrontId).orElse(""),
                catalog.items(setup, VariantSummary::code)));
    }
}
