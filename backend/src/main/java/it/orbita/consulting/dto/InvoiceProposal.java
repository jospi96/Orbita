package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Proposta di fattura per un'azienda cliente.
 *
 * @param missing dati del cliente che mancano per emetterla
 * @param payment condizioni di pagamento in parole
 * @param dueOn scadenza se si emette oggi
 * @param waitingHours ore mandate ma non ancora approvate, che non sono nella proposta
 * @param contacts referenti con un'email, a cui chiedere la conferma delle ore
 */
public record InvoiceProposal(
        UUID clientId,
        String clientName,
        List<String> missing,
        ServiceVatDto vat,
        String payment,
        LocalDate dueOn,
        BigDecimal waitingHours,
        List<InvoiceProposalLine> lines,
        List<HoursConfirmationResponse> confirmations,
        List<ClientContactDto> contacts) {}
