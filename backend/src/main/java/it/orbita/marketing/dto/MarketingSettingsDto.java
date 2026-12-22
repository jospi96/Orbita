package it.orbita.marketing.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Impostazioni del marketing.
 *
 * @param firstReminderHours ore dall'ultima modifica del carrello al primo promemoria
 * @param secondReminderHours ore al secondo; nullo = se ne manda uno solo
 * @param secondReminderCode codice sconto da offrire con il secondo
 */
public record MarketingSettingsDto(
        boolean newsletterEnabled,
        boolean cartRecoveryEnabled,
        @Min(1) @Max(72) int firstReminderHours,
        @Nullable @Min(2) @Max(240) Integer secondReminderHours,
        @Nullable @Size(max = 50) String secondReminderCode) {}
