package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import it.orbita.payroll.model.LocalTaxKind;

/** Addizionale di una regione o di un comune. */
public record LocalTaxRequest(
        @NotNull LocalTaxKind kind,
        @NotBlank @Size(max = 100) String name,
        @NotNull @Min(2020) @Max(2100) Integer incomeYear,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal exemptIncome,

        @NotEmpty @Size(max = 10) List<@Valid @NotNull BracketDto> brackets) {}
