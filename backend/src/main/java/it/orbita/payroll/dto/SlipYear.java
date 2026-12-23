package it.orbita.payroll.dto;

import java.math.BigDecimal;

/**
 * Progressivi dell'anno, cedolino compreso.
 *
 * @param taxPaid IRPEF trattenuta, al netto delle detrazioni
 * @param severance TFR maturato nell'anno
 * @param severanceFund TFR accantonato fino all'anno prima
 */
public record SlipYear(
        BigDecimal contributionBase,
        BigDecimal taxable,
        BigDecimal taxPaid,
        BigDecimal severance,
        BigDecimal severanceFund) {}
