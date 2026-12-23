package it.orbita.workforce;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import it.orbita.workforce.dto.SeniorityStatus;
import it.orbita.workforce.dto.SeniorityTerms;

import static org.assertj.core.api.Assertions.assertThat;

/** Scatti di anzianita': quando maturano e quanto valgono. */
class SeniorityTermsTest {

    private static final BigDecimal FULL = new BigDecimal(100);

    @Test
    void aStepIsPaidFromTheMonthAfterItsPeriodEnds() {
        SeniorityTerms terms = terms(LocalDate.of(2024, 5, 15));

        assertThat(terms.on(LocalDate.of(2026, 5, 31), FULL).steps()).isZero();
        SeniorityStatus june = terms.on(LocalDate.of(2026, 6, 1), FULL);
        assertThat(june.steps()).isEqualTo(1);
        assertThat(june.due()).isEqualByComparingTo("26.75");
        assertThat(june.nextOn()).isEqualTo(LocalDate.of(2028, 6, 1));
    }

    @Test
    void whoStartsOnTheFirstDayGetsItExactlyAfterThePeriod() {
        assertThat(terms(LocalDate.of(2025, 1, 1))
                        .on(LocalDate.of(2026, 12, 1), FULL)
                        .nextOn())
                .isEqualTo(LocalDate.of(2027, 1, 1));
    }

    @Test
    void stepsStopAtTheMaximumAndFollowThePartTime() {
        SeniorityStatus status = terms(LocalDate.of(2000, 1, 1)).on(LocalDate.of(2026, 1, 1), new BigDecimal(50));

        assertThat(status.steps()).isEqualTo(5);
        assertThat(status.nextOn()).isNull();
        assertThat(status.due()).isEqualByComparingTo("66.88");
    }

    private static SeniorityTerms terms(LocalDate since) {
        return new SeniorityTerms(since, 24, 5, new BigDecimal("26.75"));
    }
}
