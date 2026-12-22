package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import it.orbita.ecommerce.model.QuotePaymentMode;

/** Valori proposti per i preventivi nuovi. */
public record QuoteSettingsDto(
        @Min(1) @Max(365) int validDays, @NotNull QuotePaymentMode paymentMode) {}
