package it.orbita.billing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.billing.model.DocumentType;
import it.orbita.billing.model.SdiStatus;

/** Documento nell'elenco, in euro. Nasce da un ordine oppure ha una causale. */
public record DocumentSummaryResponse(
        UUID id,
        DocumentType type,
        String number,
        LocalDate issueDate,
        @Nullable UUID orderId,
        @Nullable String orderNumber,
        @Nullable String subject,
        String recipientName,
        BigDecimal total,
        SdiStatus sdiStatus,
        @Nullable String sdiMessage) {}
