package it.orbita.billing.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import it.orbita.billing.dto.DocumentSummaryResponse;
import it.orbita.billing.dto.IssuedDocument;
import it.orbita.billing.dto.ServiceInvoiceRequest;

/** Fatture di prestazioni, senza un ordine del negozio. Emettono nella transazione di chi chiama. */
public interface ServiceInvoiceService {

    /** Vero se l'azienda ha compilato i dati fiscali. */
    boolean configured();

    /** Data che avrebbe una fattura emessa adesso. */
    LocalDate today();

    IssuedDocument issue(ServiceInvoiceRequest request);

    /** Nota di credito dell'intera fattura. */
    IssuedDocument reverse(UUID invoiceId, String reason);

    /** Documenti con lo stato presso lo SDI. */
    List<DocumentSummaryResponse> find(Collection<UUID> ids);
}
