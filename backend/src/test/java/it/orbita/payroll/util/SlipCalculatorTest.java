package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import it.orbita.payroll.entity.Bracket;
import it.orbita.payroll.entity.TaxRules;
import it.orbita.payroll.model.TaxRule;

import static org.assertj.core.api.Assertions.assertThat;

/** Conti fatti a mano con le regole del 2026. */
class SlipCalculatorTest {

    private static final SlipCalculator.Local NO_LOCAL =
            new SlipCalculator.Local(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    private static final SlipCalculator.Shares SHARES =
            new SlipCalculator.Shares(new BigDecimal("9.19"), new BigDecimal("30"), BigDecimal.ZERO);

    private final TaxTables tables = new TaxTables(rules());

    @Test
    void aMiddleSalaryGoesFromGrossToNet() {
        // 2.500 al mese per 13: imponibile annuo 32.500 meno il 9,19% = 29.513,25.
        SlipCalculator.Slip slip = slip("2500", "29513.25");
        SlipTotalsView totals = new SlipTotalsView(slip);
        assertThat(slip.totals().contributions()).isEqualByComparingTo("229.75");
        assertThat(slip.totals().taxable()).isEqualByComparingTo("2270.25");
        // 2.270,25 x 12 = 27.243, tutto nel primo scaglione al 23%.
        assertThat(totals.amount("IRPEF lorda")).isEqualByComparingTo("-522.16");
        // 1.910 x (50.000 - 29.513,25) / 22.000 = 1.910 x 0,9312 = 1.778,59, piu' 65, per 30 giorni su 365.
        assertThat(totals.amount("Detrazione da lavoro dipendente")).isEqualByComparingTo("151.53");
        assertThat(totals.amount("Ulteriore detrazione")).isEqualByComparingTo("82.19");
        assertThat(slip.totals().netTax()).isEqualByComparingTo("288.44");
        assertThat(slip.totals().net()).isEqualByComparingTo("1981.81");
        // 2.500 / 13,5 - 0,5% di 2.500.
        assertThat(slip.totals().severance()).isEqualByComparingTo("172.69");
        assertThat(slip.totals().companyCost()).isEqualByComparingTo("3422.69");
    }

    @Test
    void lowSalariesGetTheBonuses() {
        SlipCalculator.Slip slip = slip("1100", "12986");
        SlipTotalsView totals = new SlipTotalsView(slip);
        // 1.100 - 101,09 = 998,91 al 5,3%.
        assertThat(totals.amount("Somma esente (taglio del cuneo)")).isEqualByComparingTo("52.94");
        assertThat(totals.amount("Trattamento integrativo")).isEqualByComparingTo("98.63");
        assertThat(totals.amount("Ulteriore detrazione")).isEqualByComparingTo("0");
    }

    @Test
    void highSalariesPayTheExtraContributionAndNoDeduction() {
        SlipCalculator.Slip slip = slip("6000", "70831.80");
        SlipTotalsView totals = new SlipTotalsView(slip);
        assertThat(totals.amount("Contributi INPS")).isEqualByComparingTo("-551.40");
        assertThat(totals.amount("Contributo aggiuntivo")).isEqualByComparingTo("-13.15");
        assertThat(totals.amount("Detrazione da lavoro dipendente")).isEqualByComparingTo("0");
    }

    @Test
    void deductionsNeverExceedTheTax() {
        SlipCalculator.Slip slip = slip("400", "4722.12");
        assertThat(slip.totals().netTax()).isEqualByComparingTo("0");
    }

    @Test
    void bracketsAndDeductionsFollowTheIncome() {
        assertThat(tables.incomeTax(new BigDecimal("60000"))).isEqualByComparingTo("18000");
        assertThat(tables.workDeduction(new BigDecimal("15000"))).isEqualByComparingTo("1955");
        assertThat(tables.workDeduction(new BigDecimal("28000"))).isEqualByComparingTo("1910");
        assertThat(tables.workDeduction(new BigDecimal("50000"))).isEqualByComparingTo("0");
        assertThat(tables.relief(new BigDecimal("20000"))).isEqualByComparingTo("0");
        assertThat(tables.relief(new BigDecimal("36000"))).isEqualByComparingTo("500");
        assertThat(tables.exemptPercent(new BigDecimal("8000"), new BigDecimal("16000")))
                .isEqualByComparingTo("4.8");
        assertThat(tables.exemptPercent(new BigDecimal("20000.01"), new BigDecimal("16000")))
                .isEqualByComparingTo("0");
    }

    private SlipCalculator.Slip slip(String monthly, String yearly) {
        BigDecimal pay = new BigDecimal(monthly);
        BigDecimal income = new BigDecimal(yearly);
        return SlipCalculator.calculate(
                tables,
                List.of(SlipCalculator.Line.pay("Retribuzione", new BigDecimal(26), pay, pay)),
                new SlipCalculator.Person(30, income, income, BigDecimal.ZERO, BigDecimal.ZERO, true),
                SHARES,
                NO_LOCAL);
    }

    private record SlipTotalsView(SlipCalculator.Slip slip) {

        BigDecimal amount(String label) {
            return slip.lines().stream()
                    .filter(line -> line.label().equals(label))
                    .map(SlipCalculator.Line::amount)
                    .findFirst()
                    .orElse(BigDecimal.ZERO);
        }
    }

    private static TaxRules rules() {
        LocalDate from = LocalDate.of(2026, 1, 1);
        Map<TaxRule, BigDecimal> values = new EnumMap<>(TaxRule.class);
        TaxRules rules = new TaxRules(from);
        rules.update(
                from,
                values,
                List.of(bracket("28000", "23"), bracket("50000", "33"), bracket(null, "43")),
                List.of(bracket("8500", "7.1"), bracket("15000", "5.3"), bracket("20000", "4.8")));
        return rules;
    }

    private static Bracket bracket(String upTo, String percent) {
        return new Bracket(upTo == null ? null : new BigDecimal(upTo), new BigDecimal(percent));
    }
}
