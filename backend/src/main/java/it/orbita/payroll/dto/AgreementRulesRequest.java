package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.util.Map;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import it.orbita.payroll.model.AgreementRule;

/** Regole del cedolino di un contratto nazionale; i valori che mancano restano quelli iniziali. */
public record AgreementRulesRequest(
        @NotNull Map<AgreementRule, @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 4) BigDecimal> amounts) {}
