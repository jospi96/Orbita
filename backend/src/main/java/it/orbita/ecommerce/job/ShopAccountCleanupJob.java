package it.orbita.ecommerce.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.service.ShopAccountService;

/** Cancella le sessioni e i link scaduti degli account cliente, per tutte le aziende. */
@Component
class ShopAccountCleanupJob {

    private static final Logger LOG = LoggerFactory.getLogger(ShopAccountCleanupJob.class);

    private final ShopAccountService accounts;

    ShopAccountCleanupJob(ShopAccountService accounts) {
        this.accounts = accounts;
    }

    @Scheduled(cron = "0 25 3 * * *")
    void deleteExpired() {
        long deleted = accounts.deleteExpired();
        if (deleted > 0) {
            LOG.info("Sessioni e link scaduti cancellati: {}", deleted);
        }
    }
}
