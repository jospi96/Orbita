package it.orbita.payroll.dto;

import java.math.BigDecimal;

/**
 * Progressivi dell'anno, cedolino compreso.
 *
 * @param taxPaid IRPEF trattenuta, al netto delle detrazioni
 * @param severance TFR maturato nell'anno e rimasto in azienda
 * @param severanceFund TFR accantonato fino all'anno prima
 * @param pension contributi al fondo pensione, della persona e dell'azienda
 * @param pensionSeverance TFR versato al fondo pensione
 */
public record SlipYear(
        BigDecimal contributionBase,
        BigDecimal taxable,
        BigDecimal taxPaid,
        BigDecimal severance,
        BigDecimal severanceFund,
        BigDecimal pension,
        BigDecimal pensionSeverance) {}
