package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.billing.model.SdiStatus;

/**
 * Fattura emessa a un'azienda cliente.
 *
 * @param documentId documento della Fatturazione, da cui scaricare PDF e XML
 * @param creditId nota di credito che l'ha stornata
 */
public record ClientInvoiceResponse(
        UUID id,
        UUID documentId,
        String number,
        String clientName,
        LocalDate month,
        LocalDate issuedOn,
        LocalDate dueOn,
        BigDecimal taxable,
        BigDecimal total,
        @Nullable SdiStatus sdiStatus,
        @Nullable String sdiMessage,
        @Nullable LocalDate creditedOn,
        @Nullable UUID creditId,
        @Nullable String creditNumber) {}
