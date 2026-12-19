package it.orbita.shared.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TimeUtilsTest {

    private static final Instant NINE = Instant.parse("2027-01-12T09:00:00Z");
    private static final Instant TEN = Instant.parse("2027-01-12T10:00:00Z");
    private static final Instant ELEVEN = Instant.parse("2027-01-12T11:00:00Z");

    @Test
    void earliestPicksTheFirstInstant() {
        assertThat(TimeUtils.earliest(TEN, NINE)).isEqualTo(NINE);
        assertThat(TimeUtils.earliest(NINE, TEN)).isEqualTo(NINE);
    }

    @Test
    void halfOpenIntervalsTouchingAtTheEdgeDoNotOverlap() {
        assertThat(TimeUtils.overlaps(NINE, TEN, TEN, ELEVEN)).isFalse();
        assertThat(TimeUtils.overlaps(NINE, ELEVEN, TEN, ELEVEN)).isTrue();
    }

    @Test
    void dayBoundariesFollowTheZone() {
        var rome = ZoneId.of("Europe/Rome");
        var day = LocalDate.of(2027, 1, 12);
        assertThat(TimeUtils.startOfDay(day, rome)).isEqualTo(Instant.parse("2027-01-11T23:00:00Z"));
        assertThat(TimeUtils.endOfDay(day, rome)).isEqualTo(Instant.parse("2027-01-12T23:00:00Z"));
    }
}
