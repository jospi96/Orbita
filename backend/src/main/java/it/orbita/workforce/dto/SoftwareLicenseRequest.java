package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Dati di una licenza; {@code seatCost} e' il costo di un posto per un periodo di rinnovo. */
public record SoftwareLicenseRequest(
        @NotBlank @Size(max = 200) String name,
        @Nullable @Size(max = 200) String supplier,
        @NotNull @Min(0) @Max(100_000) Integer seats,

        @Nullable @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal seatCost,

        @Nullable LocalDate renewsOn,
        @NotNull @Min(1) @Max(120) Integer renewalMonths,
        @Nullable @Size(max = 1000) String note,
        @NotNull Boolean active) {}
