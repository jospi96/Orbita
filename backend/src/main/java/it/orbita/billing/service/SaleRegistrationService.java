package it.orbita.billing.service;

import java.util.List;
import java.util.UUID;

import it.orbita.billing.dto.BillingIssueResponse;

/**
 * Registra vendite e rimborsi del negozio online: fattura se il cliente l'ha chiesta, altrimenti
 * corrispettivo; nota di credito o corrispettivo negativo per i rimborsi. Se mancano dei dati lascia
 * una segnalazione da sistemare. Ripetere la stessa registrazione non crea doppioni.
 */
public interface SaleRegistrationService {

    void orderPaid(UUID tenantId, UUID orderId, String orderNumber);

    void orderRefunded(UUID tenantId, UUID orderId, String orderNumber, UUID refundId);

    /** Vendite e rimborsi rimasti senza documento nell'azienda corrente. */
    List<BillingIssueResponse> issues();

    /** Riprova dopo aver sistemato i dati. */
    List<BillingIssueResponse> retry(UUID issueId);
}
