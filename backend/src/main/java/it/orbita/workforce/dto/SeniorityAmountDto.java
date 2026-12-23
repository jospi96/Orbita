package it.orbita.workforce.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Importo mensile lordo di uno scatto di anzianita' per un livello, a tempo pieno. */
public record SeniorityAmountDto(
        @NotBlank @Size(max = 20) String level,

        @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal amount) {}
