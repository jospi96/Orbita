package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import it.orbita.payroll.entity.Bracket;
import it.orbita.payroll.entity.TaxRules;
import it.orbita.payroll.model.TaxRule;

/** Conti con le regole di una decorrenza: scaglioni, detrazioni e bonus, tutti riferiti all'anno. */
public final class TaxTables {

    private static final BigDecimal HUNDRED = new BigDecimal(100);

    /** Decimali dei passaggi intermedi: si arrotonda ai centesimi solo alla fine. */
    private static final int PRECISION = 10;

    /** Il rapporto della detrazione si tronca alla quarta cifra, come nelle istruzioni della dichiarazione. */
    private static final int RATIO = 4;

    private final TaxRules rules;

    public TaxTables(TaxRules rules) {
        this.rules = rules;
    }

    public BigDecimal amount(TaxRule rule) {
        return rules.amount(rule);
    }

    /** Imposta lorda su un reddito annuo. */
    public BigDecimal incomeTax(BigDecimal income) {
        return progressive(rules.getTaxBrackets(), income);
    }

    /** Ogni scaglione tassa solo la parte di reddito che ci cade dentro. */
    public static BigDecimal progressive(List<Bracket> brackets, BigDecimal income) {
        BigDecimal tax = BigDecimal.ZERO;
        BigDecimal from = BigDecimal.ZERO;
        for (Bracket bracket : brackets) {
            BigDecimal to = bracket.getUpTo() == null ? income : income.min(bracket.getUpTo());
            if (to.compareTo(from) <= 0) {
                break;
            }
            tax = tax.add(percent(to.subtract(from), bracket.getPercent()));
            from = to;
        }
        return tax;
    }

    /** Detrazione da lavoro dipendente per un anno intero. */
    public BigDecimal workDeduction(BigDecimal income) {
        BigDecimal low = amount(TaxRule.LOW_INCOME);
        BigDecimal middle = amount(TaxRule.MIDDLE_INCOME);
        BigDecimal high = amount(TaxRule.HIGH_INCOME);
        if (income.compareTo(low) <= 0) {
            return amount(TaxRule.LOW_DEDUCTION);
        }
        if (income.compareTo(middle) <= 0) {
            return amount(TaxRule.MIDDLE_DEDUCTION)
                    .add(amount(TaxRule.MIDDLE_DEDUCTION_EXTRA).multiply(ratio(middle, income, low)));
        }
        return income.compareTo(high) < 0
                ? amount(TaxRule.MIDDLE_DEDUCTION).multiply(ratio(high, income, middle))
                : BigDecimal.ZERO;
    }

    /** Aumento della detrazione, che non dipende dai giorni lavorati. */
    public BigDecimal boost(BigDecimal income) {
        return income.compareTo(amount(TaxRule.BOOST_FROM)) > 0 && income.compareTo(amount(TaxRule.BOOST_TO)) <= 0
                ? amount(TaxRule.BOOST)
                : BigDecimal.ZERO;
    }

    /** Ulteriore detrazione per un anno intero: intera, poi in calo fino a zero. */
    public BigDecimal relief(BigDecimal income) {
        BigDecimal full = amount(TaxRule.RELIEF_FULL_TO);
        BigDecimal end = amount(TaxRule.RELIEF_TO);
        if (income.compareTo(amount(TaxRule.RELIEF_FROM)) <= 0 || income.compareTo(end) >= 0) {
            return BigDecimal.ZERO;
        }
        return income.compareTo(full) <= 0
                ? amount(TaxRule.RELIEF)
                : amount(TaxRule.RELIEF).multiply(ratio(end, income, full));
    }

    /**
     * Percentuale della somma esente; zero sopra l'ultimo limite.
     *
     * @param total reddito complessivo, che decide se spetta
     * @param work reddito da lavoro riportato all'anno intero, che decide la percentuale
     */
    public BigDecimal exemptPercent(BigDecimal total, BigDecimal work) {
        List<Bracket> brackets = rules.getExemptBrackets();
        if (brackets.isEmpty() || !within(brackets.getLast(), total)) {
            return BigDecimal.ZERO;
        }
        return brackets.stream()
                .filter(bracket -> within(bracket, work))
                .findFirst()
                .map(Bracket::getPercent)
                .orElse(BigDecimal.ZERO);
    }

    private static boolean within(Bracket bracket, BigDecimal income) {
        return bracket.getUpTo() == null || income.compareTo(bracket.getUpTo()) <= 0;
    }

    public static BigDecimal percent(BigDecimal amount, BigDecimal percent) {
        return amount.multiply(percent).divide(HUNDRED, PRECISION, RoundingMode.HALF_UP);
    }

    /** Quanto manca alla fine di un intervallo, in rapporto alla sua lunghezza. */
    private static BigDecimal ratio(BigDecimal end, BigDecimal income, BigDecimal start) {
        BigDecimal width = end.subtract(start);
        return width.signum() <= 0 ? BigDecimal.ZERO : end.subtract(income).divide(width, RATIO, RoundingMode.DOWN);
    }
}
