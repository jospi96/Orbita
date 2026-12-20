package it.orbita.product.dto;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Genera le varianti dalle combinazioni dei valori scelti. Le combinazioni gia' presenti non si
 * toccano; le nuove prendono {@code price} e un codice composto dal codice del prodotto e dai valori.
 */
public record GenerateVariantsRequest(
        @NotEmpty @Size(max = 5) List<@Valid AttributeSelection> attributes,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal price) {}
