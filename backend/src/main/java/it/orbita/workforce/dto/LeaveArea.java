package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Assenze di chi ha fatto l'accesso.
 *
 * @param dailyHours ore di una giornata intera
 * @param vacation saldo ferie; nullo se nessun contratto ne prevede, come per gli esterni
 */
public record LeaveArea(
        String employeeName,
        BigDecimal dailyHours,
        @Nullable LeaveBalance vacation,
        @Nullable LeaveBalance permit,
        List<AbsenceResponse> absences) {}
