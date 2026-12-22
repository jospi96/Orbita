package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.jspecify.annotations.Nullable;

/**
 * Regole delle recensioni.
 *
 * @param moderated se vero si pubblicano solo dopo l'approvazione
 * @param requestDays giorni dopo la consegna in cui invitare il cliente a recensire; nullo = nessun invito
 */
public record ReviewSettingsDto(
        boolean enabled,
        boolean moderated,
        @Nullable @Min(1) @Max(60) Integer requestDays) {}
