package it.orbita.shared.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/** Utility per date e orari, sempre espliciti sul fuso orario. */
public final class TimeUtils {

    private TimeUtils() {}

    public static Instant earliest(Instant first, Instant second) {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
        return first.isBefore(second) ? first : second;
    }

    /** Inizio del giorno {@code date} nel fuso {@code zone}. */
    public static Instant startOfDay(LocalDate date, ZoneId zone) {
        return date.atStartOfDay(zone).toInstant();
    }

    /** Fine esclusiva del giorno {@code date} nel fuso {@code zone} (inizio del giorno dopo). */
    public static Instant endOfDay(LocalDate date, ZoneId zone) {
        return date.plusDays(1).atStartOfDay(zone).toInstant();
    }

    /** True se gli intervalli semi-aperti [startA, endA) e [startB, endB) si sovrappongono. */
    public static boolean overlaps(Instant startA, Instant endA, Instant startB, Instant endB) {
        return startA.isBefore(endB) && endA.isAfter(startB);
    }
}
