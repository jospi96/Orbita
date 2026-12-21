package it.orbita.ecommerce.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.service.OrderAdminService;

/** Ogni 15 minuti annulla gli ordini il cui pagamento (es. bonifico) non e' arrivato entro la scadenza. */
@Component
class OrderPaymentExpiryJob {

    private static final Logger LOG = LoggerFactory.getLogger(OrderPaymentExpiryJob.class);

    private final OrderAdminService orders;

    OrderPaymentExpiryJob(OrderAdminService orders) {
        this.orders = orders;
    }

    @Scheduled(cron = "0 */15 * * * *")
    void cancelOverdue() {
        int cancelled = orders.cancelOverdue();
        if (cancelled > 0) {
            LOG.info("Ordini annullati per pagamento non arrivato: {}", cancelled);
        }
    }
}
