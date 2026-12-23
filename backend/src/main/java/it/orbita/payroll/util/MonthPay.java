package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import it.orbita.workforce.dto.PayTerms;

/** Retribuzione di un mese secondo i contratti in corso, prima di voci aggiunte e trattenute. */
public final class MonthPay {

    /** Un mese vale sempre 26 giorni di paga; se il contratto non copre tutto il mese, in proporzione. */
    private static final BigDecimal PAID_DAYS = new BigDecimal(26);

    private static final BigDecimal HUNDRED = new BigDecimal(100);
    private static final int PRECISION = 10;

    private final YearMonth month;
    private final List<PayTerms> terms;

    /** @param terms contratti della persona che toccano il mese, dal piu' vecchio */
    public MonthPay(YearMonth month, List<PayTerms> terms) {
        this.month = month;
        this.terms = List.copyOf(terms);
    }

    /** Contratti che toccano un mese. */
    public static List<PayTerms> during(YearMonth month, List<PayTerms> contracts) {
        return contracts.stream()
                .filter(contract -> contract.overlaps(month.atDay(1), month.atEndOfMonth()))
                .toList();
    }

    /** Contratto con cui finisce il mese: da' la paga oraria e i dati in testa al cedolino. */
    public PayTerms current() {
        return terms.getLast();
    }

    /** Paga mensile con il part-time gia' applicato. */
    public static BigDecimal monthly(PayTerms terms) {
        return share(fullTime(terms), terms);
    }

    /** Importo a tempo pieno in proporzione all'orario del contratto. */
    public static BigDecimal share(BigDecimal amount, PayTerms terms) {
        return amount.multiply(terms.partTimePercent()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    /** Paga di un'ora: e' la stessa anche con il part-time. */
    public static BigDecimal hourly(PayTerms terms) {
        return fullTime(terms).divide(terms.hourlyDivisor(), 5, RoundingMode.HALF_UP);
    }

    private static BigDecimal fullTime(PayTerms terms) {
        return terms.basePay().add(terms.seniorityPay()).add(terms.superminimum());
    }

    /** Giorni di calendario coperti da un contratto. */
    public int days() {
        return (int) terms.stream()
                .mapToLong(contract -> ChronoUnit.DAYS.between(first(contract), last(contract)) + 1)
                .sum();
    }

    /** Paga base del mese, senza scatti e superminimo, in proporzione a orario e giorni. */
    public BigDecimal basePay() {
        BigDecimal whole = BigDecimal.valueOf(payable(month.atDay(1), month.atEndOfMonth()));
        return terms.stream()
                .map(contract -> share(contract.basePay(), contract)
                        .multiply(BigDecimal.valueOf(payable(first(contract), last(contract))))
                        .divide(whole, 2, RoundingMode.HALF_UP))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public List<SlipCalculator.Line> lines() {
        BigDecimal whole = BigDecimal.valueOf(payable(month.atDay(1), month.atEndOfMonth()));
        List<SlipCalculator.Line> lines = new ArrayList<>();
        for (PayTerms contract : terms) {
            BigDecimal covered = BigDecimal.valueOf(payable(first(contract), last(contract)));
            BigDecimal amount = monthly(contract).multiply(covered).divide(whole, 2, RoundingMode.HALF_UP);
            BigDecimal days = PAID_DAYS.multiply(covered).divide(whole, 2, RoundingMode.HALF_UP);
            BigDecimal daily = monthly(contract).divide(PAID_DAYS, 5, RoundingMode.HALF_UP);
            lines.add(SlipCalculator.Line.pay("Retribuzione ordinaria, giorni", days, daily, amount));
        }
        return lines;
    }

    /** Giorni dal lunedi' al sabato. */
    private static long payable(LocalDate from, LocalDate to) {
        return from.datesUntil(to.plusDays(1))
                .filter(day -> day.getDayOfWeek() != DayOfWeek.SUNDAY)
                .count();
    }

    private LocalDate first(PayTerms contract) {
        return contract.startsOn().isBefore(month.atDay(1)) ? month.atDay(1) : contract.startsOn();
    }

    private LocalDate last(PayTerms contract) {
        LocalDate end = contract.endsOn();
        return end == null || end.isAfter(month.atEndOfMonth()) ? month.atEndOfMonth() : end;
    }

    /** Parte dell'anno coperta dai contratti, da 0 a 1. */
    public static BigDecimal yearShare(int year, List<PayTerms> contracts) {
        LocalDate start = LocalDate.of(year, 1, 1);
        LocalDate end = LocalDate.of(year, 12, 31);
        long days = contracts.stream()
                .mapToLong(contract -> {
                    LocalDate from = contract.startsOn().isBefore(start) ? start : contract.startsOn();
                    LocalDate to =
                            contract.endsOn() == null || contract.endsOn().isAfter(end) ? end : contract.endsOn();
                    return Math.max(0, ChronoUnit.DAYS.between(from, to) + 1);
                })
                .sum();
        return BigDecimal.valueOf(days).divide(BigDecimal.valueOf(end.getDayOfYear()), PRECISION, RoundingMode.HALF_UP);
    }
}
