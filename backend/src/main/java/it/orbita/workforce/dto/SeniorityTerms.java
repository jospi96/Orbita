package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Regola degli scatti di anzianita' applicata a una persona.
 *
 * @param since giorno da cui conta l'anzianita'
 * @param amount importo mensile lordo di uno scatto, a tempo pieno
 */
public record SeniorityTerms(LocalDate since, int everyMonths, int maxSteps, BigDecimal amount) {

    /** Situazione in un giorno, con gli importi in proporzione all'orario. */
    public SeniorityStatus on(LocalDate day, BigDecimal partTimePercent) {
        int steps = 0;
        while (steps < maxSteps && !paidFrom(steps + 1).isAfter(day)) {
            steps++;
        }
        return new SeniorityStatus(
                since,
                steps,
                maxSteps,
                share(amount, partTimePercent),
                share(amount.multiply(BigDecimal.valueOf(steps)), partTimePercent),
                steps == maxSteps ? null : paidFrom(steps + 1));
    }

    /** Uno scatto si paga dal primo giorno del mese dopo quello in cui il periodo si compie. */
    private LocalDate paidFrom(int step) {
        return since.plusMonths((long) step * everyMonths)
                .minusDays(1)
                .withDayOfMonth(1)
                .plusMonths(1);
    }

    private static BigDecimal share(BigDecimal value, BigDecimal percent) {
        return value.multiply(percent).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
    }
}
