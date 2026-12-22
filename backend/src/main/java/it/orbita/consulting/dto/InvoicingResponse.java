package it.orbita.consulting.dto;

import java.util.List;

/**
 * Cosa si puo' fatturare fino a un mese.
 *
 * @param configured falso se mancano i dati fiscali dell'azienda
 */
public record InvoicingResponse(boolean configured, List<InvoiceProposal> proposals) {}
