package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Cedolino di una persona in un mese. */
public record SlipResponse(
        UUID employeeId,
        String employeeName,
        @Nullable String taxCode,
        LocalDate month,
        String agreementName,
        String level,
        BigDecimal partTimePercent,
        BigDecimal monthlyPay,
        BigDecimal hourlyPay,
        BigDecimal workedHours,
        BigDecimal vacationHours,
        BigDecimal permitHours,
        List<SlipLineResponse> lines,
        SlipTotals totals,
        List<PayEntryResponse> entries,
        List<String> warnings) {}
