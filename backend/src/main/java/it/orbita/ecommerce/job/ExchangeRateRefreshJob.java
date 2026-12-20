package it.orbita.ecommerce.job;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.service.ExchangeRateService;

/** Aggiorna i cambi dalla BCE ogni giorno (la BCE li pubblica verso le 16) e all'avvio se non ce ne sono. */
@Component
class ExchangeRateRefreshJob {

    private final ExchangeRateService rates;
    private final boolean enabled;

    ExchangeRateRefreshJob(
            ExchangeRateService rates, @Value("${orbita.shop.exchange-rates.enabled:true}") boolean enabled) {
        this.rates = rates;
        this.enabled = enabled;
    }

    @EventListener(ApplicationReadyEvent.class)
    void refreshWhenEmpty() {
        if (enabled && rates.list().isEmpty()) {
            rates.refreshFromEcb();
        }
    }

    @Scheduled(cron = "${orbita.shop.exchange-rates.cron:0 30 17 * * *}", zone = "Europe/Rome")
    void refreshDaily() {
        if (enabled) {
            rates.refreshFromEcb();
        }
    }
}
