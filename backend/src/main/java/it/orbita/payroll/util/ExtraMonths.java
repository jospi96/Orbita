package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

import it.orbita.payroll.entity.AgreementRules;
import it.orbita.payroll.model.AgreementRule;
import it.orbita.payroll.model.SlipKind;
import it.orbita.workforce.dto.PayTerms;

/** Tredicesima, quattordicesima e loro ratei: un dodicesimo per ogni mese lavorato almeno 15 giorni. */
public final class ExtraMonths {

    private static final int DECEMBER = 12;
    private static final int MIN_DAYS = 15;
    private static final BigDecimal MONTHS = new BigDecimal(12);

    private ExtraMonths() {}

    /** Mese in cui si paga; zero se il contratto non la prevede. */
    public static int payMonth(SlipKind kind, AgreementRules rules, PayTerms terms) {
        return switch (kind) {
            case ORDINARY -> 0;
            case THIRTEENTH ->
                terms.monthsPerYear() > DECEMBER
                        ? rules.amount(AgreementRule.THIRTEENTH_MONTH).intValue()
                        : 0;
            case FOURTEENTH ->
                terms.monthsPerYear() > DECEMBER + 1
                        ? rules.amount(AgreementRule.FOURTEENTH_MONTH).intValue()
                        : 0;
        };
    }

    /** Riga della mensilita' pagata intera nel suo mese; vuota se non e' maturato niente. */
    public static Optional<SlipCalculator.Line> paid(SlipKind kind, YearMonth month, List<PayTerms> contracts) {
        YearMonth last = kind == SlipKind.THIRTEENTH ? month : month.minusMonths(1);
        return line(kind.label(), last.minusMonths(DECEMBER - 1L), last, contracts);
    }

    /** Ratei non ancora pagati a chi smette in questo mese. */
    public static Optional<SlipCalculator.Line> left(
            SlipKind kind, YearMonth month, int payMonth, List<PayTerms> contracts) {
        if (payMonth == 0) {
            return Optional.empty();
        }
        YearMonth thisYear = YearMonth.of(month.getYear(), payMonth);
        String label = "Ratei " + kind.label().toLowerCase(Locale.ITALIAN);
        if (kind == SlipKind.THIRTEENTH) {
            // La tredicesima copre l'anno solare: nel suo mese e' gia' un cedolino a parte.
            return month.isBefore(thisYear)
                    ? line(label, YearMonth.of(month.getYear(), 1), month, contracts)
                    : Optional.empty();
        }
        return line(label, month.isBefore(thisYear) ? thisYear.minusYears(1) : thisYear, month, contracts);
    }

    private static Optional<SlipCalculator.Line> line(
            String label, YearMonth from, YearMonth to, List<PayTerms> contracts) {
        long count = Stream.iterate(from, month -> !month.isAfter(to), month -> month.plusMonths(1))
                .filter(month -> earned(month, contracts))
                .count();
        if (count == 0) {
            return Optional.empty();
        }
        BigDecimal pay = MonthPay.monthly(at(to, contracts));
        BigDecimal months = BigDecimal.valueOf(count);
        BigDecimal share = pay.divide(MONTHS, 5, RoundingMode.HALF_UP);
        BigDecimal amount = pay.multiply(months).divide(MONTHS, 2, RoundingMode.HALF_UP);
        return Optional.of(SlipCalculator.Line.pay(label + ", mesi", months, share, amount));
    }

    private static boolean earned(YearMonth month, List<PayTerms> contracts) {
        List<PayTerms> valid = MonthPay.during(month, contracts);
        return !valid.isEmpty() && new MonthPay(month, valid).days() >= MIN_DAYS;
    }

    /** L'ultimo contratto in corso entro il mese indicato. */
    private static PayTerms at(YearMonth month, List<PayTerms> contracts) {
        return contracts.stream()
                .filter(contract -> !contract.startsOn().isAfter(month.atEndOfMonth()))
                .reduce((first, second) -> second)
                .orElseThrow();
    }
}
