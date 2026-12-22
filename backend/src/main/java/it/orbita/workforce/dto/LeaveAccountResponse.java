package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Saldi di una persona e come si calcolano.
 *
 * @param vacationYear ferie annue scritte per lei; nullo = quelle del contratto nazionale
 */
public record LeaveAccountResponse(
        UUID employeeId,
        String employeeName,
        LocalDate countedFrom,
        BigDecimal vacationOpening,
        BigDecimal permitOpening,
        @Nullable BigDecimal vacationYear,
        @Nullable BigDecimal permitYear,
        @Nullable LeaveBalance vacation,
        @Nullable LeaveBalance permit) {}
