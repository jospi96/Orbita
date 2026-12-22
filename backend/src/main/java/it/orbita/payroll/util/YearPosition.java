package it.orbita.payroll.util;

import java.math.BigDecimal;

/**
 * Quanto si e' gia' pagato e trattenuto in un anno: serve al conguaglio.
 *
 * @param extraContribution contributo aggiuntivo gia' trattenuto
 * @param taxPaid IRPEF gia' trattenuta, al netto delle detrazioni
 * @param days giorni di rapporto gia' usati per le detrazioni
 */
public record YearPosition(
        BigDecimal contributionBase,
        BigDecimal extraContribution,
        BigDecimal taxable,
        BigDecimal taxPaid,
        BigDecimal exemptSum,
        BigDecimal bonus,
        BigDecimal severance,
        int days) {

    public static final YearPosition ZERO = new YearPosition(
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            0);

    public YearPosition plus(YearPosition other) {
        return new YearPosition(
                contributionBase.add(other.contributionBase),
                extraContribution.add(other.extraContribution),
                taxable.add(other.taxable),
                taxPaid.add(other.taxPaid),
                exemptSum.add(other.exemptSum),
                bonus.add(other.bonus),
                severance.add(other.severance),
                days + other.days);
    }
}
