package it.orbita.billing.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.billing.model.DocumentType;
import it.orbita.billing.model.SdiStatus;

/**
 * Documento completo, in euro.
 *
 * @param subject causale, se il documento non nasce da un ordine
 * @param dueOn scadenza del pagamento
 * @param relatedNumber fattura a cui si riferisce la nota di credito
 * @param stampDuty bollo a carico dell'azienda, fuori dal totale
 * @param correctable vero se si possono ancora correggere i dati del cliente e reinviare
 */
public record DocumentResponse(
        UUID id,
        DocumentType type,
        String number,
        LocalDate issueDate,
        @Nullable UUID orderId,
        @Nullable String orderNumber,
        @Nullable String subject,
        @Nullable LocalDate dueOn,
        @Nullable String relatedNumber,
        RecipientDto recipient,
        @Nullable String reason,
        List<DocumentLineResponse> lines,
        List<VatSummaryResponse> vatSummary,
        BigDecimal taxable,
        BigDecimal vat,
        BigDecimal total,
        BigDecimal stampDuty,
        SdiStatus sdiStatus,
        @Nullable String sdiProvider,
        @Nullable String sdiMessage,
        @Nullable Instant sentAt,
        @Nullable Instant outcomeAt,
        String fileName,
        boolean correctable) {}
