package it.orbita.ecommerce.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Acquisto di un preventivo. Prezzi e spedizione sono quelli del preventivo: tariffa di spedizione e
 * codice sconto di {@code order} non si usano.
 */
public record QuoteOrderRequest(
        int revision, @NotNull @Valid PlaceOrderRequest order) {}
