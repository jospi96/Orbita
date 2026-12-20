package it.orbita.ecommerce.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.service.ShopCartService;

/** Cancella i carrelli scaduti (oltre 60 giorni senza modifiche), per tutte le aziende. */
@Component
class CartCleanupJob {

    private static final Logger LOG = LoggerFactory.getLogger(CartCleanupJob.class);

    private final ShopCartService carts;

    CartCleanupJob(ShopCartService carts) {
        this.carts = carts;
    }

    @Scheduled(cron = "0 15 3 * * *")
    void deleteExpired() {
        long deleted = carts.deleteExpired();
        if (deleted > 0) {
            LOG.info("Carrelli scaduti cancellati: {}", deleted);
        }
    }
}
