package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Voce di paga da aggiungere a un mese: ore o importo, secondo la voce. */
public record PayEntryRequest(
        @NotNull UUID itemId,
        @Nullable @Size(max = 200) String note,

        @Nullable @DecimalMin("0.01") @Digits(integer = 4, fraction = 2)
        BigDecimal quantity,

        @Nullable @DecimalMin("0.01") @Digits(integer = 8, fraction = 2)
        BigDecimal amount) {}
