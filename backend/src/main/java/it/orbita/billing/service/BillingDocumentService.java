package it.orbita.billing.service;

import java.util.UUID;

import it.orbita.billing.dto.BillingFile;
import it.orbita.billing.dto.DocumentPageResponse;
import it.orbita.billing.dto.DocumentQuery;
import it.orbita.billing.dto.DocumentResponse;
import it.orbita.billing.dto.IssueInvoiceRequest;
import it.orbita.billing.dto.OrderBillingStatus;
import it.orbita.billing.dto.RecipientDto;
import it.orbita.billing.dto.SdiOutcomeRequest;

/** Fatture e note di credito dell'azienda. */
public interface BillingDocumentService {

    DocumentPageResponse search(DocumentQuery query, int page, int size);

    DocumentResponse get(UUID id);

    /** Fattura o corrispettivo di un ordine; vuoto finche' l'ordine non e' incassato. */
    OrderBillingStatus ofOrder(UUID orderId);

    /** Fattura chiesta dopo l'acquisto: storna il corrispettivo e riemette i rimborsi come note di credito. */
    DocumentResponse issue(IssueInvoiceRequest request);

    /** Corregge il cliente di un documento non ancora accettato e prepara un nuovo file con lo stesso numero. */
    DocumentResponse correct(UUID id, RecipientDto recipient);

    /** Invia subito allo SDI con l'intermediario attivo. */
    DocumentResponse send(UUID id);

    /** Scrive a mano l'esito, per chi carica il file sul portale. */
    DocumentResponse recordOutcome(UUID id, SdiOutcomeRequest request);

    BillingFile xml(UUID id);

    BillingFile pdf(UUID id);
}
