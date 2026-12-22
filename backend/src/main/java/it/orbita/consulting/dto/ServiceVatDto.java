package it.orbita.consulting.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * IVA delle prestazioni.
 *
 * @param nature codice natura, obbligatorio con aliquota zero, es. N2.1 per i clienti esteri
 * @param note riferimento di legge da scrivere in fattura
 */
public record ServiceVatDto(
        @NotNull @DecimalMin("0") @DecimalMax("99") @Digits(integer = 2, fraction = 2)
        BigDecimal rate,

        @Nullable @Pattern(regexp = "N[1-7](\\.[1-9])?") String nature,
        @Nullable @Size(max = 100) String note) {}
