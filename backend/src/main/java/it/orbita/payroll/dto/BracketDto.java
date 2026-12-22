package it.orbita.payroll.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

/** Scaglione: fino a {@code upTo} compreso, o senza limite se manca. */
public record BracketDto(
        @Nullable @DecimalMin("0.01") @Digits(integer = 10, fraction = 2)
        BigDecimal upTo,

        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 3)
        BigDecimal percent) {}
