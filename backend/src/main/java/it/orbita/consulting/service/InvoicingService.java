package it.orbita.consulting.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import it.orbita.consulting.dto.ClientInvoiceRequest;
import it.orbita.consulting.dto.ClientInvoiceResponse;
import it.orbita.consulting.dto.ConfirmationRequest;
import it.orbita.consulting.dto.InvoicingResponse;

/** Dalle ore approvate alla fattura del cliente. */
public interface InvoicingService {

    /** Una proposta per cliente con il lavoro non ancora fatturato fino al mese indicato. */
    InvoicingResponse proposals(LocalDate month);

    List<ClientInvoiceResponse> invoices();

    ClientInvoiceResponse issue(ClientInvoiceRequest request);

    /** Storna l'intera fattura: il suo lavoro torna da fatturare. */
    ClientInvoiceResponse credit(UUID id, String reason);

    /** Manda al cliente le ore da confermare. */
    void askConfirmation(ConfirmationRequest request);
}
