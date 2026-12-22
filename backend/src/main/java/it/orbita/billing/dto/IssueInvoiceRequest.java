package it.orbita.billing.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Fattura chiesta dopo l'acquisto. Senza intestatario valgono i dati lasciati al checkout. */
public record IssueInvoiceRequest(
        @NotBlank @Size(max = 20) String orderNumber,
        @Nullable @Valid RecipientDto recipient) {}
