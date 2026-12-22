package it.orbita.consulting.dto;

import java.math.BigDecimal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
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
 * @param hoursPerDay ore di una giornata venduta
 * @param budgetAlertPercent budget usato oltre il quale una commessa viene segnalata
 * @param vat IVA delle fatture dei clienti che non ne hanno una loro
 */
public record ConsultingSettingsDto(
        @NotNull @Min(1) @Max(365) Integer offerValidDays,
        @Nullable @Size(max = 1000) String letterhead,
        @Nullable @Size(max = 4000) String offerTerms,
        @Nullable @Email @Size(max = 254) String notificationEmail,
        @NotNull @DecimalMin("1") @DecimalMax("24") BigDecimal hoursPerDay,
        @NotNull @Min(1) @Max(100) Integer budgetAlertPercent,
        @NotNull @Valid ServiceVatDto vat) {}
