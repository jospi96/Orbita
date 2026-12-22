package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.dto.LocalDuesDto;
import it.orbita.payroll.entity.LocalTax;

/** Addizionali regionali e comunali: quanto si deve su un reddito e in quali rate. */
public final class LocalTaxes {

    /** I saldi si pagano da gennaio a novembre, l'acconto comunale da marzo a novembre. */
    private static final int BALANCE_INSTALLMENTS = 11;

    private static final int ADVANCE_INSTALLMENTS = 9;
    private static final BigDecimal ADVANCE_PERCENT = new BigDecimal(30);

    private LocalTaxes() {}

    /** Rate di un mese. */
    public static SlipCalculator.Local installments(LocalDuesDto due, int month) {
        return new SlipCalculator.Local(
                until(due.region(), month, BALANCE_INSTALLMENTS)
                        .subtract(until(due.region(), month - 1, BALANCE_INSTALLMENTS)),
                until(due.town(), month, BALANCE_INSTALLMENTS)
                        .subtract(until(due.town(), month - 1, BALANCE_INSTALLMENTS)),
                until(due.townAdvance(), advance(month), ADVANCE_INSTALLMENTS)
                        .subtract(until(due.townAdvance(), advance(month) - 1, ADVANCE_INSTALLMENTS)));
    }

    /** Quello che manca, tutto insieme, a chi smette in questo mese. */
    public static SlipCalculator.Local remaining(LocalDuesDto due, int month) {
        return new SlipCalculator.Local(
                due.region().subtract(until(due.region(), month - 1, BALANCE_INSTALLMENTS)),
                due.town().subtract(until(due.town(), month - 1, BALANCE_INSTALLMENTS)),
                due.townAdvance().subtract(until(due.townAdvance(), advance(month) - 1, ADVANCE_INSTALLMENTS)));
    }

    private static int advance(int month) {
        return month - (BALANCE_INSTALLMENTS - ADVANCE_INSTALLMENTS);
    }

    /** Somma delle prime {@code n} rate: cosi' tutte insieme fanno sempre il totale, senza centesimi persi. */
    private static BigDecimal until(BigDecimal total, int n, int count) {
        return total.multiply(BigDecimal.valueOf(Math.clamp(n, 0, count)))
                .divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    /** Addizionale su un reddito annuo; niente se manca o se il reddito e' esente. */
    public static BigDecimal due(@Nullable LocalTax tax, BigDecimal income) {
        return tax == null || income.compareTo(tax.getExemptIncome()) <= 0
                ? BigDecimal.ZERO
                : TaxTables.progressive(tax.getBrackets(), income).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Addizionali da trattenere l'anno dopo.
     *
     * @param paidAdvance acconto comunale gia' trattenuto quest'anno
     */
    public static LocalDuesDto next(BigDecimal region, BigDecimal town, BigDecimal paidAdvance) {
        return new LocalDuesDto(
                region,
                town.subtract(paidAdvance).max(BigDecimal.ZERO),
                TaxTables.percent(town, ADVANCE_PERCENT).setScale(2, RoundingMode.HALF_UP));
    }
}
