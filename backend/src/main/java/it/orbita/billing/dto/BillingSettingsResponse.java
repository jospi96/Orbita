package it.orbita.billing.dto;

import org.jspecify.annotations.Nullable;

/**
 * @param settings nulle finche' l'azienda non le compila: fino ad allora non si emette nulla
 * @param provider intermediario attivo per l'invio allo SDI, se c'e'
 */
public record BillingSettingsResponse(
        @Nullable BillingSettingsDto settings, @Nullable String provider) {}
