package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Minimo mensile lordo di un livello, a tempo pieno, da una data in poi. */
public record AgreementMinimumDto(
        @NotBlank @Size(max = 20) String level,
        @NotNull LocalDate validFrom,

        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2)
        BigDecimal amount) {}
