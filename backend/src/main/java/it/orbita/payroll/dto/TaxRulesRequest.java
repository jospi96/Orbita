package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import it.orbita.payroll.model.TaxRule;

/** Regole valide da una data; i valori che mancano restano quelli iniziali. */
public record TaxRulesRequest(
        @NotNull LocalDate validFrom,

        @NotNull Map<TaxRule, @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 4) BigDecimal> amounts,

        @NotEmpty @Size(max = 10) List<@Valid @NotNull BracketDto> taxBrackets,
        @NotNull @Size(max = 10) List<@Valid @NotNull BracketDto> exemptBrackets) {}
