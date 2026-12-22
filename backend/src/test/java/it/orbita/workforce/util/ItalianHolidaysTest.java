package it.orbita.workforce.util;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ItalianHolidaysTest {

    @Test
    void easterMovesEveryYear() {
        assertThat(ItalianHolidays.easter(2024)).isEqualTo("2024-03-31");
        assertThat(ItalianHolidays.easter(2026)).isEqualTo("2026-04-05");
        assertThat(ItalianHolidays.easter(2027)).isEqualTo("2027-03-28");
        assertThat(ItalianHolidays.easter(2038)).isEqualTo("2038-04-25");
        assertThat(ItalianHolidays.on(LocalDate.of(2027, 3, 29))).contains("Pasquetta");
    }

    @Test
    void saintFrancisIsAHolidayOnlySince2026() {
        assertThat(ItalianHolidays.on(LocalDate.of(2025, 10, 4))).isEmpty();
        assertThat(ItalianHolidays.on(LocalDate.of(2027, 10, 4))).contains("San Francesco");
        assertThat(ItalianHolidays.on(LocalDate.of(2027, 10, 5))).isEmpty();
    }
}
