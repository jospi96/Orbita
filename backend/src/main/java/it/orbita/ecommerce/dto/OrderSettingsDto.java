package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Regole di resi, account cliente e avvisi, comuni a tutte le insegne dell'azienda. */
public record OrderSettingsDto(
        boolean returnsEnabled,
        @Min(1) @Max(365) int returnDays,
        boolean refundShipping,
        @Nullable @Size(max = 2000) String returnInstructions,
        boolean accountsEnabled,
        @Nullable @Size(max = 200) String googleClientId,
        boolean notifyEmail,
        boolean notifySms,
        boolean notifyWhatsapp) {}
