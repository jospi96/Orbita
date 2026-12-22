package it.orbita.shared.activity;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import it.orbita.shared.tenancy.TenantContext;

/** Annota nel registro attivita' le operazioni del back office dell'azienda corrente. */
@Component
public class ActivityLog {

    private final ApplicationEventPublisher events;

    ActivityLog(ApplicationEventPublisher events) {
        this.events = events;
    }

    /**
     * Da chiamare dentro la transazione dell'operazione: se fallisce sparisce anche l'annotazione.
     *
     * @param action codice breve, es. {@code ORDER_SHIPPED}
     * @param summary descrizione leggibile, es. "Ordine W-00012 spedito"
     */
    public void record(String action, String summary) {
        events.publishEvent(new ActivityRecorded(action, summary, TenantContext.require()));
    }
}
