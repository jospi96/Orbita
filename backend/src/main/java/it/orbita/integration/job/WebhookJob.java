package it.orbita.integration.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import it.orbita.integration.service.WebhookDispatchService;

/** Consegna i webhook in attesa e fa pulizia di quelli vecchi. */
@Component
class WebhookJob {

    private static final Logger LOG = LoggerFactory.getLogger(WebhookJob.class);

    private final WebhookDispatchService webhooks;

    WebhookJob(WebhookDispatchService webhooks) {
        this.webhooks = webhooks;
    }

    @Scheduled(fixedDelayString = "${orbita.webhooks.delivery-delay:PT10S}")
    void deliver() {
        webhooks.deliverDue();
    }

    @Scheduled(cron = "${orbita.webhooks.purge-cron:0 40 3 * * *}")
    void purge() {
        int deleted = webhooks.purge();
        if (deleted > 0) {
            LOG.info("Consegne di webhook eliminate: {}", deleted);
        }
    }
}
