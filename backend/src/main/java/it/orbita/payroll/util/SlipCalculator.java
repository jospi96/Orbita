package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.dto.SlipTotals;
import it.orbita.payroll.model.SlipSection;
import it.orbita.payroll.model.TaxRule;

/** Dal lordo al netto: contributi, imposta, bonus, addizionali, conguaglio e TFR di un cedolino. */
public final class SlipCalculator {

    private static final BigDecimal MONTHS = new BigDecimal(12);
    private static final BigDecimal YEAR_DAYS = new BigDecimal(365);
    private static final int PRECISION = 10;

    private final TaxTables tables;
    private final Person person;
    private final Shares shares;
    private final @Nullable Pension pension;
    private final @Nullable YearPosition before;
    private final List<Line> lines = new ArrayList<>();

    private SlipCalculator(Situation situation) {
        this.tables = situation.tables();
        this.person = situation.person();
        this.shares = situation.shares();
        this.pension = situation.pension();
        this.before = situation.before();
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

        /** Cambia solo il netto. */
        public static Line other(String label, BigDecimal amount) {
            return result(SlipSection.OTHER, label, amount);
        }

        static Line result(SlipSection section, String label, BigDecimal amount) {
            return new Line(section, label, null, null, amount, false, false, false);
        }
    }

    /**
     * Situazione fiscale della persona.
     *
     * @param days giorni di rapporto nel mese, per le detrazioni; zero per tredicesima e quattordicesima
     * @param yearlyWork reddito da lavoro previsto nell'anno
     * @param fullYearWork lo stesso reddito, come se lavorasse tutto l'anno
     * @param fixedTerm contratto a termine: ha un minimo di detrazione piu' alto
     */
    public record Person(
            int days,
            BigDecimal yearlyWork,
            BigDecimal fullYearWork,
            BigDecimal otherIncome,
            BigDecimal otherDeductions,
            boolean bonuses,
            boolean fixedTerm) {}

    /** Percentuali dei contributi. */
    public record Shares(BigDecimal employee, BigDecimal company, BigDecimal accident) {}

    /** Rate del mese delle addizionali. */
    public record Local(BigDecimal region, BigDecimal town, BigDecimal townAdvance) {

        public static final Local NONE = new Local(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    /**
     * Iscrizione a un fondo pensione, in percentuali.
     *
     * @param base retribuzione su cui si calcolano i contributi; nulla = quella che conta per il TFR
     */
    public record Pension(@Nullable BigDecimal base, BigDecimal employee, BigDecimal company, BigDecimal severance) {}

    /** Versamenti al fondo pensione. */
    public record PensionShare(BigDecimal base, BigDecimal employee, BigDecimal company, BigDecimal severance) {

        static final PensionShare NONE =
                new PensionShare(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

        /** Contributi della persona e dell'azienda: insieme contano per il limite non tassato. */
        BigDecimal contributions() {
            return employee.add(company);
        }
    }

    /**
     * Regole e dati con cui si calcola.
     *
     * @param pension nullo se il TFR resta in azienda
     *
     * @param before quanto pagato prima nell'anno: se c'e', il cedolino fa il conguaglio
     */
    public record Situation(
            TaxTables tables,
            Person person,
            Shares shares,
            Local local,
            @Nullable Pension pension,
            @Nullable YearPosition before) {}

    public record Slip(List<Line> lines, SlipTotals totals, YearPosition position, PensionShare pension) {}

    public static Slip calculate(List<Line> earnings, Situation situation) {
        return new SlipCalculator(situation).run(earnings, situation.local());
    }

    private Slip run(List<Line> earnings, Local local) {
        lines.addAll(earnings);
        BigDecimal gross = sum(line -> line.section() == SlipSection.EARNINGS);
        // L'imponibile previdenziale si dichiara in euro interi.
        BigDecimal base = sum(Line::contributed).max(BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP);
        BigDecimal normal = cents(TaxTables.percent(base, shares.employee()));
        withheld(SlipSection.CONTRIBUTIONS, "Contributi INPS", base, shares.employee(), normal);
        BigDecimal extra = extraContribution(base);
        BigDecimal contributions = normal.add(extra);
        BigDecimal severance = cents(sum(Line::severance)
                        .divide(tables.amount(TaxRule.SEVERANCE_DIVISOR), PRECISION, RoundingMode.HALF_UP)
                        .subtract(TaxTables.percent(base, tables.amount(TaxRule.SEVERANCE_CONTRIBUTION))))
                .max(BigDecimal.ZERO);
        PensionShare fund = pension(severance);
        BigDecimal taxable = sum(Line::taxed)
                .subtract(contributions)
                .subtract(fund.employee())
                .add(overPensionLimit(fund))
                .max(BigDecimal.ZERO);
        BigDecimal netTax = tax(taxable);
        BigDecimal exempt = exemptSum(taxable);
        BigDecimal bonus = bonus(taxable);
        withheld("Addizionale regionale, rata", local.region());
        withheld("Addizionale comunale, rata", local.town());
        withheld("Acconto addizionale comunale, rata", local.townAdvance());

        BigDecimal company = cents(TaxTables.percent(base, shares.company().add(shares.accident()))
                .add(TaxTables.percent(fund.company(), tables.amount(TaxRule.PENSION_SOLIDARITY_PERCENT))));
        // Le indennita' che l'azienda anticipa per l'INPS sono tassate ma senza contributi: le recupera.
        BigDecimal advanced =
                sum(line -> line.section() == SlipSection.EARNINGS && line.taxed() && !line.contributed());
        SlipTotals totals = new SlipTotals(
                gross,
                base,
                contributions,
                taxable,
                netTax,
                sum(line -> true),
                severance,
                company,
                gross.subtract(advanced).add(company).add(severance).add(fund.company()));
        // Le voci aggiunte che cambiano solo il netto vanno in fondo.
        lines.sort(Comparator.comparing(Line::section));
        return new Slip(
                List.copyOf(lines),
                totals,
                new YearPosition(
                        base,
                        extra,
                        taxable,
                        netTax,
                        exempt,
                        bonus,
                        severance.subtract(fund.severance()),
                        person.days(),
                        fund.contributions(),
                        fund.severance()),
                fund);
    }

    private PensionShare pension(BigDecimal severance) {
        if (pension == null) {
            return PensionShare.NONE;
        }
        BigDecimal whole = sum(Line::severance).max(BigDecimal.ZERO);
        BigDecimal base = pension.base() == null ? whole : pension.base().min(whole);
        PensionShare share = new PensionShare(
                base,
                cents(TaxTables.percent(base, pension.employee())),
                cents(TaxTables.percent(base, pension.company())),
                cents(TaxTables.percent(severance, pension.severance())));
        withheld(SlipSection.CONTRIBUTIONS, "Fondo pensione", base, pension.employee(), share.employee());
        return share;
    }

    /** Contributi dell'anno oltre il limite non tassato: si aggiungono al reddito nel conguaglio. */
    private BigDecimal overPensionLimit(PensionShare share) {
        if (before == null) {
            return BigDecimal.ZERO;
        }
        return before.pension()
                .add(share.contributions())
                .subtract(tables.amount(TaxRule.PENSION_LIMIT))
                .max(BigDecimal.ZERO);
    }

    private BigDecimal extraContribution(BigDecimal base) {
        BigDecimal percent = tables.amount(TaxRule.EXTRA_CONTRIBUTION_PERCENT);
        BigDecimal over = base.subtract(tables.amount(TaxRule.EXTRA_CONTRIBUTION_THRESHOLD))
                .max(BigDecimal.ZERO);
        BigDecimal extra = cents(TaxTables.percent(over, percent));
        withheld(SlipSection.CONTRIBUTIONS, "Contributo aggiuntivo", over, percent, extra);
        if (before == null) {
            return extra;
        }
        BigDecimal yearlyOver = before.contributionBase()
                .add(base)
                .subtract(tables.amount(TaxRule.EXTRA_CONTRIBUTION_YEAR))
                .max(BigDecimal.ZERO);
        BigDecimal due = cents(TaxTables.percent(yearlyOver, percent))
                .subtract(before.extraContribution())
                .subtract(extra);
        withheld(SlipSection.CONTRIBUTIONS, "Conguaglio contributo aggiuntivo", null, null, due);
        return extra.add(due);
    }

    private BigDecimal tax(BigDecimal taxable) {
        BigDecimal gross = cents(monthly(tables.incomeTax(taxable.multiply(MONTHS))));
        withheld(SlipSection.TAXES, "IRPEF lorda", taxable, null, gross);
        BigDecimal income = person.yearlyWork().add(person.otherIncome());
        BigDecimal left = gross;
        left = deduct(
                left,
                "Detrazione da lavoro dipendente",
                daily(tables.workDeduction(income).add(tables.boost(income)), person.days()));
        left = deduct(left, "Ulteriore detrazione", daily(tables.relief(income), person.days()));
        BigDecimal net =
                person.days() == 0 ? left : deduct(left, "Altre detrazioni", monthly(person.otherDeductions()));
        if (before == null) {
            return net;
        }
        BigDecimal due = yearlyTax(before.taxable().add(taxable), days())
                .subtract(before.taxPaid())
                .subtract(net);
        withheld(SlipSection.TAXES, "Conguaglio IRPEF dell'anno", null, null, due);
        return net.add(due);
    }

    /** Imposta dell'anno intero, con il reddito vero al posto di quello previsto. */
    private BigDecimal yearlyTax(BigDecimal taxable, int days) {
        BigDecimal income = taxable.add(person.otherIncome());
        BigDecimal work = daily(tables.workDeduction(income), days);
        if (income.compareTo(tables.amount(TaxRule.LOW_INCOME)) <= 0) {
            work = work.max(
                    tables.amount(person.fixedTerm() ? TaxRule.FIXED_TERM_MIN_DEDUCTION : TaxRule.MIN_DEDUCTION));
        }
        BigDecimal deductions = work.add(tables.boost(income))
                .add(daily(tables.relief(income), days))
                .add(daily(person.otherDeductions(), days));
        return cents(tables.incomeTax(taxable).subtract(deductions).max(BigDecimal.ZERO));
    }

    /** Una detrazione non puo' superare l'imposta rimasta. */
    private BigDecimal deduct(BigDecimal tax, String label, BigDecimal deduction) {
        BigDecimal used = cents(deduction).min(tax);
        add(Line.result(SlipSection.TAXES, label, used));
        return tax.subtract(used);
    }

    private BigDecimal exemptSum(BigDecimal taxable) {
        BigDecimal now =
                person.bonuses() ? exempt(taxable, person.yearlyWork(), person.fullYearWork()) : BigDecimal.ZERO;
        add(Line.other("Somma esente (taglio del cuneo)", now));
        if (before == null) {
            return now;
        }
        BigDecimal year = before.taxable().add(taxable);
        BigDecimal fullYear = days() == 0
                ? year
                : year.multiply(YEAR_DAYS).divide(BigDecimal.valueOf(days()), 2, RoundingMode.HALF_UP);
        BigDecimal right = person.bonuses() ? exempt(year, year, fullYear) : BigDecimal.ZERO;
        BigDecimal due = right.subtract(before.exemptSum()).subtract(now);
        add(Line.other("Conguaglio somma esente", due));
        return now.add(due);
    }

    private BigDecimal exempt(BigDecimal amount, BigDecimal yearly, BigDecimal fullYear) {
        return cents(TaxTables.percent(amount, tables.exemptPercent(yearly.add(person.otherIncome()), fullYear)));
    }

    private BigDecimal bonus(BigDecimal taxable) {
        BigDecimal now = bonus(person.yearlyWork(), person.days(), 1);
        add(Line.other("Trattamento integrativo", now));
        if (before == null) {
            return now;
        }
        BigDecimal due = bonus(before.taxable().add(taxable), days(), days())
                .subtract(before.bonus())
                .subtract(now);
        add(Line.other("Conguaglio trattamento integrativo", due));
        return now.add(due);
    }

    /**
     * Spetta con un reddito basso, se l'imposta supera la detrazione da lavoro ridotta.
     *
     * @param comparedDays giorni a cui riferire la detrazione nel confronto; 1 = si guarda l'anno intero previsto
     */
    private BigDecimal bonus(BigDecimal work, int days, int comparedDays) {
        BigDecimal income = work.add(person.otherIncome());
        if (!person.bonuses() || income.compareTo(tables.amount(TaxRule.BONUS_INCOME)) > 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal needed = tables.workDeduction(income).subtract(tables.amount(TaxRule.BONUS_ALLOWANCE));
        if (comparedDays > 1) {
            needed = daily(needed, comparedDays);
        }
        return tables.incomeTax(work).compareTo(needed) > 0
                ? cents(daily(tables.amount(TaxRule.BONUS), days))
                : BigDecimal.ZERO;
    }

    /** Giorni dell'anno con questo mese compreso; l'anno bisestile conta come gli altri. */
    private int days() {
        int past = before == null ? 0 : before.days();
        return Math.min(YEAR_DAYS.intValue(), past + person.days());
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

    private static BigDecimal daily(BigDecimal yearly, int days) {
        return yearly.multiply(BigDecimal.valueOf(days)).divide(YEAR_DAYS, PRECISION, RoundingMode.HALF_UP);
    }

    private static BigDecimal monthly(BigDecimal yearly) {
        return yearly.divide(MONTHS, PRECISION, RoundingMode.HALF_UP);
    }

    private static BigDecimal cents(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
