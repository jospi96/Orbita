package it.orbita.integration.service;

import java.util.UUID;

import it.orbita.integration.model.WebhookEvent;

/** Prepara e consegna i webhook, fuori dalle richieste degli utenti. */
public interface WebhookDispatchService {

    void orderChanged(UUID tenantId, WebhookEvent event, UUID orderId);

    void productChanged(UUID tenantId, UUID productId);

    void stockChanged(UUID tenantId, UUID variantId);

    /** Consegna i messaggi in attesa di tutte le aziende; restituisce quanti ne ha provati. */
    int deliverDue();

    /** Elimina le consegne vecchie di oltre un mese. */
    int purge();
}
