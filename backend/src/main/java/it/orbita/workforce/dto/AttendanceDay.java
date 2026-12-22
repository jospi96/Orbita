package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.LeaveType;

/**
 * Giorno di una persona ai fini delle paghe.
 *
 * @param expected ore previste da contratto e calendario
 * @param absences ore di assenza approvate, per motivo
 * @param employed falso se quel giorno la persona non ha un contratto
 * @param sicknessDay quale giorno di malattia e', da 1; zero se non e' malato
 */
public record AttendanceDay(
        LocalDate day,
        BigDecimal expected,
        BigDecimal worked,
        Map<LeaveType, BigDecimal> absences,
        @Nullable String holiday,
        boolean employed,
        int sicknessDay) {

    public BigDecimal absent() {
        return absences.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Ore oltre quelle previste. */
    public BigDecimal extra() {
        return worked.add(absent()).subtract(expected).max(BigDecimal.ZERO);
    }

    /** Ore previste che non risultano ne' lavorate ne' giustificate. */
    public BigDecimal missing() {
        return expected.subtract(worked).subtract(absent()).max(BigDecimal.ZERO);
    }
}
