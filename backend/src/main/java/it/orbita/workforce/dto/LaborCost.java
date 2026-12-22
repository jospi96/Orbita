package it.orbita.workforce.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/**
 * Stima di quanto costa una persona all'azienda. Per gli esterni ci sono solo costo orario e giornaliero.
 *
 * @param workableHours ore dell'anno meno ferie, permessi e festivita'
 */
public record LaborCost(
        @Nullable BigDecimal monthlyGross,
        @Nullable BigDecimal annualGross,
        @Nullable BigDecimal contributions,
        @Nullable BigDecimal severance,
        @Nullable BigDecimal annualCost,
        @Nullable BigDecimal workableHours,
        BigDecimal hourlyCost,
        BigDecimal dailyCost) {}
