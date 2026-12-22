package it.orbita.payroll.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.model.PayItemKind;
import it.orbita.payroll.model.PayItemUnit;

/** Voce di paga. */
public record PayItemRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull PayItemKind kind,
        @NotNull PayItemUnit unit,

        @Nullable @DecimalMin("0") @DecimalMax("999") @Digits(integer = 3, fraction = 2)
        BigDecimal hourlyPercent,

        boolean contributed,
        boolean taxed,
        boolean severance,
        boolean active) {}
