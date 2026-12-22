package it.orbita.payroll.dto;

import java.math.BigDecimal;

/** Totali di un cedolino. */
public record SlipTotals(
        BigDecimal gross,
        BigDecimal contributionBase,
        BigDecimal contributions,
        BigDecimal taxable,
        BigDecimal netTax,
        BigDecimal net,
        BigDecimal severance,
        BigDecimal companyContributions,
        BigDecimal companyCost) {}
