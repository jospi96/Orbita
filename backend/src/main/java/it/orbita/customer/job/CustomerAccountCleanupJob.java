package it.orbita.customer.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import it.orbita.customer.service.CustomerAccountService;

/** Cancella le sessioni e i link scaduti degli account cliente, per tutte le aziende. */
@Component
class CustomerAccountCleanupJob {

    private static final Logger LOG = LoggerFactory.getLogger(CustomerAccountCleanupJob.class);

    private final CustomerAccountService accounts;

    CustomerAccountCleanupJob(CustomerAccountService accounts) {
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
