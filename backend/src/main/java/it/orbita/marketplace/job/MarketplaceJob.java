package it.orbita.marketplace.job;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import it.orbita.marketplace.service.MarketplaceSyncService;

/** Allinea i marketplace con catalogo e magazzino. */
@Component
class MarketplaceJob {

    private final MarketplaceSyncService marketplaces;

    MarketplaceJob(MarketplaceSyncService marketplaces) {
        this.marketplaces = marketplaces;
    }

    @Scheduled(fixedDelayString = "${orbita.marketplace.sync-delay:PT1M}")
    void sync() {
        marketplaces.syncDue();
    }
}
