package it.orbita.billing.event;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.modulith.events.Externalized;

import it.orbita.billing.model.DocumentType;

/** Pubblicato quando nasce una fattura o una nota di credito. {@code total} e' in euro; l'ordine manca per le prestazioni. */
@Externalized("orbita.billing.invoice-issued::#{tenantId()}")
public record InvoiceIssued(
        UUID tenantId,
        UUID documentId,
        DocumentType type,
        String number,
        @Nullable UUID orderId,
        BigDecimal total) {}
