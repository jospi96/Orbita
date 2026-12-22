package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import it.orbita.payroll.model.TaxRule;

/** TFR: rivalutazione di fine anno e liquidazione a chi smette. */
public final class SeverancePay {

    private static final BigDecimal MONTHS = new BigDecimal(12);
    private static final BigDecimal YEAR_DAYS = new BigDecimal(365);
    private static final int PRECISION = 10;

    private SeverancePay() {}

    /**
     * Rivalutazione del fondo di inizio anno, gia' al netto della sua imposta.
     *
     * @param month mese in cui si chiude il conto: 12 a fine anno
     */
    public static BigDecimal revaluation(TaxTables tables, BigDecimal fund, int month) {
        BigDecimal gross = TaxTables.percent(fund, tables.amount(TaxRule.SEVERANCE_REVALUATION))
                .multiply(BigDecimal.valueOf(month))
                .divide(MONTHS, PRECISION, RoundingMode.HALF_UP);
        return gross.subtract(TaxTables.percent(gross, tables.amount(TaxRule.SEVERANCE_REVALUATION_TAX)))
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Righe della liquidazione. L'imposta e' separata: l'aliquota media su un anno di TFR medio moltiplicato per
     * 12. L'Agenzia delle Entrate la ricalcola poi sui redditi degli anni prima.
     *
     * @param taxed TFR maturato, senza rivalutazioni che hanno gia' la loro imposta
     * @param days giorni di servizio
     */
    public static List<SlipCalculator.Line> paid(
            TaxTables tables, BigDecimal taxed, BigDecimal revaluation, long days) {
        if (taxed.signum() == 0) {
            return List.of();
        }
        BigDecimal reference = taxed.multiply(MONTHS)
                .multiply(YEAR_DAYS)
                .divide(BigDecimal.valueOf(Math.max(1, days)), PRECISION, RoundingMode.HALF_UP);
        BigDecimal tax = tables.incomeTax(reference).multiply(taxed).divide(reference, 2, RoundingMode.HALF_UP);
        return List.of(
                SlipCalculator.Line.other("TFR", taxed.add(revaluation)),
                SlipCalculator.Line.other("Imposta sul TFR", tax.negate()));
    }
}
