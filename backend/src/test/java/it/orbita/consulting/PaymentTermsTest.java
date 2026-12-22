package it.orbita.consulting;

import java.time.LocalDate;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import it.orbita.consulting.util.PaymentTerms;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentTermsTest {

    @ParameterizedTest
    @CsvSource({
        "2027-01-31, 0, false, 2027-01-31",
        "2027-01-31, 30, false, 2027-03-02",
        "2027-01-10, 0, true, 2027-01-31",
        "2027-01-31, 30, true, 2027-02-28",
        "2027-11-05, 90, true, 2028-02-29",
        "2027-01-10, 45, true, 2027-03-17"
    })
    void endOfMonthCountsWholeMonths(LocalDate issued, int days, boolean endOfMonth, LocalDate due) {
        assertThat(PaymentTerms.dueOn(issued, days, endOfMonth)).isEqualTo(due);
    }
}
