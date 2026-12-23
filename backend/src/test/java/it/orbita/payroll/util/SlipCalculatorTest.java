package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import it.orbita.payroll.entity.Bracket;
import it.orbita.payroll.entity.TaxRules;
import it.orbita.payroll.model.TaxRule;

import static org.assertj.core.api.Assertions.assertThat;

/** Conti fatti a mano con le regole del 2026. */
class SlipCalculatorTest {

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
    void theSettlementMakesTheYearExact() {
        // Undici mesi da 2.500 e la tredicesima, poi dicembre con il conguaglio.
        BigDecimal income = new BigDecimal("29513.25");
        YearPosition before = YearPosition.ZERO;
        for (int days : List.of(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 0)) {
            before = before.plus(
                    calculate(new BigDecimal(2500), income, days, null).position());
        }
        SlipCalculator.Slip december = calculate(new BigDecimal(2500), income, 31, before);
        YearPosition year = before.plus(december.position());
        assertThat(year.taxable()).isEqualByComparingTo("29513.25");
        // 28.000 x 23% + 1.513,25 x 33% = 6.939,37; detrazioni 1.778,59 + 65 + 1.000.
        assertThat(year.taxPaid()).isEqualByComparingTo("4095.78");
        assertThat(year.exemptSum()).isEqualByComparingTo("0");
        assertThat(year.days()).isEqualTo(365);
    }

    @Test
    void bonusesPaidWithTheWrongForecastGoBack() {
        YearPosition before = new YearPosition(
                new BigDecimal(30000),
                BigDecimal.ZERO,
                new BigDecimal(27000),
                new BigDecimal(4000),
                new BigDecimal(300),
                new BigDecimal(200),
                BigDecimal.ZERO,
                334,
                null,
                null);
        SlipCalculator.Slip slip = calculate(new BigDecimal(1000), new BigDecimal(11000), 31, before);
        assertThat(before.plus(slip.position()).exemptSum()).isEqualByComparingTo("0");
        assertThat(before.plus(slip.position()).bonus()).isEqualByComparingTo("0");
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
        return calculate(pay, income, 30, null);
    }

    @Test
    void thePensionFundTakesContributionsAndSeverance() {
        SlipCalculator.Pension fund = new SlipCalculator.Pension(
                new BigDecimal("2000"), new BigDecimal("1.2"), new BigDecimal("2"), new BigDecimal("100"));
        BigDecimal income = new BigDecimal("29513.25");
        SlipCalculator.Slip slip = calculate(new BigDecimal(2500), income, 30, fund, null);
        assertThat(new SlipTotalsView(slip).amount("Fondo pensione")).isEqualByComparingTo("-24");
        // 2.500 - 229,75 di INPS - 24: l'INPS si paga anche sulla parte che va al fondo.
        assertThat(slip.totals().contributions()).isEqualByComparingTo("229.75");
        assertThat(slip.totals().taxable()).isEqualByComparingTo("2246.25");
        assertThat(slip.pension().company()).isEqualByComparingTo("40");
        assertThat(slip.pension().severance()).isEqualByComparingTo("172.69");
        // In azienda non resta TFR; il costo sale di 40 euro piu' il 10% di solidarieta'.
        assertThat(slip.position().severance()).isEqualByComparingTo("0");
        assertThat(slip.totals().companyCost()).isEqualByComparingTo("3466.69");
    }

    @Test
    void contributionsOverTheYearlyLimitAreTaxedInTheSettlement() {
        SlipCalculator.Pension fund =
                new SlipCalculator.Pension(null, new BigDecimal("4"), new BigDecimal("2"), new BigDecimal("100"));
        YearPosition before = new YearPosition(
                new BigDecimal(27500),
                BigDecimal.ZERO,
                new BigDecimal(24000),
                new BigDecimal(3000),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                334,
                new BigDecimal(5250),
                BigDecimal.ZERO);
        SlipCalculator.Slip slip = calculate(new BigDecimal(2500), new BigDecimal(29000), 31, fund, before);
        // 5.250 + 100 + 50 = 5.400: 100 oltre il limite di 5.300 tornano nel reddito.
        assertThat(slip.totals().taxable()).isEqualByComparingTo("2270.25");
    }

    private SlipCalculator.Slip calculate(BigDecimal pay, BigDecimal income, int days, @Nullable YearPosition before) {
        return calculate(pay, income, days, null, before);
    }

    private SlipCalculator.Slip calculate(
            BigDecimal pay,
            BigDecimal income,
            int days,
            SlipCalculator.@Nullable Pension pension,
            @Nullable YearPosition before) {
        return SlipCalculator.calculate(
                List.of(SlipCalculator.Line.pay("Retribuzione", new BigDecimal(26), pay, pay)),
                new SlipCalculator.Situation(
                        tables,
                        new SlipCalculator.Person(days, income, income, BigDecimal.ZERO, BigDecimal.ZERO, true, false),
                        SHARES,
                        SlipCalculator.Local.NONE,
                        pension,
                        before));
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
