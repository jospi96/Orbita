package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Condizioni economiche di un contratto, per chi calcola le paghe. Importi mensili lordi a tempo pieno. */
public record PayTerms(
        LocalDate startsOn,
        @Nullable LocalDate endsOn,
        UUID agreementId,
        String agreementName,
        String level,
        int monthsPerYear,
        BigDecimal hourlyDivisor,
        BigDecimal partTimePercent,
        BigDecimal basePay,
        BigDecimal seniorityPay,
        BigDecimal superminimum) {

    public boolean overlaps(LocalDate from, LocalDate to) {
        return !startsOn.isAfter(to) && (endsOn == null || !endsOn.isBefore(from));
    }
}
