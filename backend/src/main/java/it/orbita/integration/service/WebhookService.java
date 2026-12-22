package it.orbita.integration.service;

import java.util.List;
import java.util.UUID;

import it.orbita.integration.dto.WebhookDeliveryPageResponse;
import it.orbita.integration.dto.WebhookDeliveryResponse;
import it.orbita.integration.dto.WebhookRequest;
import it.orbita.integration.dto.WebhookResponse;

/** Webhook dell'azienda corrente e loro consegne. */
public interface WebhookService {

    List<WebhookResponse> list();

    WebhookResponse create(WebhookRequest request);

    WebhookResponse update(UUID id, WebhookRequest request);

    /** Cambia il segreto delle firme; quello vecchio non vale piu'. */
    WebhookResponse rotateSecret(UUID id);

    void delete(UUID id);

    /** Mette in coda un messaggio di prova. */
    WebhookDeliveryResponse test(UUID id);

    WebhookDeliveryPageResponse deliveries(UUID id, int page, int size);

    /** Rimanda un messaggio gia' provato. */
    WebhookDeliveryResponse retry(UUID deliveryId);
}
