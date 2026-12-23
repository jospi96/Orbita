package it.orbita.payroll.util;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/**
 * Quanto si e' gia' pagato e trattenuto in un anno: serve al conguaglio.
 *
 * @param extraContribution contributo aggiuntivo gia' trattenuto
 * @param taxPaid IRPEF gia' trattenuta, al netto delle detrazioni
 * @param severance TFR rimasto in azienda
 * @param days giorni di rapporto gia' usati per le detrazioni
 * @param pension contributi al fondo pensione, della persona e dell'azienda; mancano nei mesi chiusi piu' vecchi
 * @param pensionSeverance TFR versato al fondo pensione
 */
public record YearPosition(
        BigDecimal contributionBase,
        BigDecimal extraContribution,
        BigDecimal taxable,
        BigDecimal taxPaid,
        BigDecimal exemptSum,
        BigDecimal bonus,
        BigDecimal severance,
        int days,
        @Nullable BigDecimal pension,
        @Nullable BigDecimal pensionSeverance) {

    public static final YearPosition ZERO = new YearPosition(
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            0,
            BigDecimal.ZERO,
            BigDecimal.ZERO);

    public YearPosition {
        pension = pension == null ? BigDecimal.ZERO : pension;
        pensionSeverance = pensionSeverance == null ? BigDecimal.ZERO : pensionSeverance;
    }

    public YearPosition plus(YearPosition other) {
        return new YearPosition(
                contributionBase.add(other.contributionBase),
                extraContribution.add(other.extraContribution),
                taxable.add(other.taxable),
                taxPaid.add(other.taxPaid),
                exemptSum.add(other.exemptSum),
                bonus.add(other.bonus),
                severance.add(other.severance),
                days + other.days,
                pension.add(other.pension),
                pensionSeverance.add(other.pensionSeverance));
    }
}
