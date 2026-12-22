package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.dto.SlipTotals;
import it.orbita.payroll.model.SlipSection;
import it.orbita.payroll.model.TaxRule;

/** Dal lordo al netto: contributi, imposta, bonus, addizionali e TFR di un cedolino. */
public final class SlipCalculator {

    private static final BigDecimal MONTHS = new BigDecimal(12);
    private static final BigDecimal YEAR_DAYS = new BigDecimal(365);
    private static final int PRECISION = 10;

    private final TaxTables tables;
    private final Person person;
    private final Shares shares;
    private final List<Line> lines = new ArrayList<>();

    private SlipCalculator(TaxTables tables, Person person, Shares shares) {
        this.tables = tables;
        this.person = person;
        this.shares = shares;
    }

    /** Riga del cedolino, con gli imponibili in cui entra. */
    public record Line(
            SlipSection section,
            String label,
            @Nullable BigDecimal quantity,
            @Nullable BigDecimal rate,
            BigDecimal amount,
            boolean contributed,
            boolean taxed,
            boolean severance) {

        /** Retribuzione normale: entra in tutti gli imponibili. */
        public static Line pay(String label, BigDecimal quantity, BigDecimal rate, BigDecimal amount) {
            return new Line(SlipSection.EARNINGS, label, quantity, rate, amount, true, true, true);
        }

        static Line result(SlipSection section, String label, BigDecimal amount) {
            return new Line(section, label, null, null, amount, false, false, false);
        }
    }

    /**
     * Situazione fiscale della persona.
     *
     * @param days giorni di rapporto nel mese, per le detrazioni
     * @param yearlyWork reddito da lavoro previsto nell'anno
     * @param fullYearWork lo stesso reddito, come se lavorasse tutto l'anno
     */
    public record Person(
            int days,
            BigDecimal yearlyWork,
            BigDecimal fullYearWork,
            BigDecimal otherIncome,
            BigDecimal otherDeductions,
            boolean bonuses) {}

    /** Percentuali dei contributi. */
    public record Shares(BigDecimal employee, BigDecimal company, BigDecimal accident) {}

    /** Rate del mese delle addizionali. */
    public record Local(BigDecimal region, BigDecimal town, BigDecimal townAdvance) {}

    public record Slip(List<Line> lines, SlipTotals totals) {}

    public static Slip calculate(TaxTables tables, List<Line> earnings, Person person, Shares shares, Local local) {
        return new SlipCalculator(tables, person, shares).run(earnings, local);
    }

    private Slip run(List<Line> earnings, Local local) {
        lines.addAll(earnings);
        BigDecimal gross = sum(line -> line.section() == SlipSection.EARNINGS);
        // L'imponibile previdenziale si dichiara in euro interi.
        BigDecimal base = sum(Line::contributed).max(BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP);
        BigDecimal contributions = contributions(base);
        BigDecimal taxable = sum(Line::taxed).subtract(contributions).max(BigDecimal.ZERO);
        BigDecimal netTax = tax(taxable);
        bonuses(taxable);
        withheld("Addizionale regionale, rata", local.region());
        withheld("Addizionale comunale, rata", local.town());
        withheld("Acconto addizionale comunale, rata", local.townAdvance());

        BigDecimal net = sum(line -> true);
        BigDecimal severance = cents(sum(Line::severance)
                        .divide(tables.amount(TaxRule.SEVERANCE_DIVISOR), PRECISION, RoundingMode.HALF_UP)
                        .subtract(TaxTables.percent(base, tables.amount(TaxRule.SEVERANCE_CONTRIBUTION))))
                .max(BigDecimal.ZERO);
        BigDecimal company = cents(TaxTables.percent(base, shares.company().add(shares.accident())));
        SlipTotals totals = new SlipTotals(
                gross,
                base,
                contributions,
                taxable,
                netTax,
                net,
                severance,
                company,
                gross.add(company).add(severance));
        return new Slip(List.copyOf(lines), totals);
    }

    private BigDecimal contributions(BigDecimal base) {
        BigDecimal normal = cents(TaxTables.percent(base, shares.employee()));
        withheld(SlipSection.CONTRIBUTIONS, "Contributi INPS", base, shares.employee(), normal);
        BigDecimal over = base.subtract(tables.amount(TaxRule.EXTRA_CONTRIBUTION_THRESHOLD));
        if (over.signum() <= 0) {
            return normal;
        }
        BigDecimal percent = tables.amount(TaxRule.EXTRA_CONTRIBUTION_PERCENT);
        BigDecimal extra = cents(TaxTables.percent(over, percent));
        withheld(SlipSection.CONTRIBUTIONS, "Contributo aggiuntivo", over, percent, extra);
        return normal.add(extra);
    }

    private BigDecimal tax(BigDecimal taxable) {
        BigDecimal gross = cents(monthly(tables.incomeTax(taxable.multiply(MONTHS))));
        withheld(SlipSection.TAXES, "IRPEF lorda", taxable, null, gross);
        BigDecimal income = person.yearlyWork().add(person.otherIncome());
        BigDecimal left = gross;
        left = deduct(
                left,
                "Detrazione da lavoro dipendente",
                tables.workDeduction(income).add(tables.boost(income)));
        left = deduct(left, "Ulteriore detrazione", tables.relief(income));
        return deductYearly(left, "Altre detrazioni", monthly(person.otherDeductions()));
    }

    private BigDecimal deduct(BigDecimal tax, String label, BigDecimal yearly) {
        return deductYearly(tax, label, daily(yearly));
    }

    /** Una detrazione non puo' superare l'imposta rimasta. */
    private BigDecimal deductYearly(BigDecimal tax, String label, BigDecimal deduction) {
        BigDecimal used = cents(deduction).min(tax);
        add(Line.result(SlipSection.TAXES, label, used));
        return tax.subtract(used);
    }

    private void bonuses(BigDecimal taxable) {
        if (!person.bonuses()) {
            return;
        }
        BigDecimal income = person.yearlyWork().add(person.otherIncome());
        add(Line.result(
                SlipSection.OTHER,
                "Somma esente (taglio del cuneo)",
                cents(TaxTables.percent(taxable, tables.exemptPercent(income, person.fullYearWork())))));
        BigDecimal needed = tables.workDeduction(income).subtract(tables.amount(TaxRule.BONUS_ALLOWANCE));
        if (income.compareTo(tables.amount(TaxRule.BONUS_INCOME)) <= 0
                && tables.incomeTax(person.yearlyWork()).compareTo(needed) > 0) {
            add(Line.result(SlipSection.OTHER, "Trattamento integrativo", cents(daily(tables.amount(TaxRule.BONUS)))));
        }
    }

    private void withheld(String label, BigDecimal amount) {
        withheld(SlipSection.OTHER, label, null, null, amount);
    }

    private void withheld(
            SlipSection section,
            String label,
            @Nullable BigDecimal quantity,
            @Nullable BigDecimal rate,
            BigDecimal amount) {
        add(new Line(section, label, quantity, rate, amount.negate(), false, false, false));
    }

    private void add(Line line) {
        if (line.amount().signum() != 0) {
            lines.add(line);
        }
    }

    private BigDecimal sum(Predicate<Line> which) {
        return lines.stream().filter(which).map(Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal daily(BigDecimal yearly) {
        return yearly.multiply(BigDecimal.valueOf(person.days())).divide(YEAR_DAYS, PRECISION, RoundingMode.HALF_UP);
    }

    private static BigDecimal monthly(BigDecimal yearly) {
        return yearly.divide(MONTHS, PRECISION, RoundingMode.HALF_UP);
    }

    private static BigDecimal cents(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
