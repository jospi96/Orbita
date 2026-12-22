package it.orbita.consulting.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Valori proposti per le offerte nuove.
 *
 * @param letterhead indirizzo, partita IVA e contatti in testa al PDF
 * @param notificationEmail chi riceve le risposte dei clienti; nulla = gli amministratori
 */
public record ConsultingSettingsDto(
        @NotNull @Min(1) @Max(365) Integer offerValidDays,
        @Nullable @Size(max = 1000) String letterhead,
        @Nullable @Size(max = 4000) String offerTerms,
        @Nullable @Email @Size(max = 254) String notificationEmail) {}
