package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.model.SlipKind;

/**
 * Cedolino di una persona in un mese.
 *
 * @param extraHours ore oltre l'orario, da pagare o meno come straordinario
 * @param nextDues addizionali da trattenere l'anno dopo, nel cedolino che fa il conguaglio
 * @param severanceFund TFR accantonato in tutto a fine anno, nel cedolino che fa il conguaglio
 */
public record SlipResponse(
        UUID employeeId,
        String employeeName,
        @Nullable String taxCode,
        @Nullable String jobTitle,
        LocalDate hiredOn,
        LocalDate month,
        SlipKind kind,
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
        @Nullable LocalDuesDto nextDues,
        @Nullable BigDecimal severanceFund,
        BigDecimal extraHours,
        List<PayEntryResponse> entries,
        List<String> warnings) {}
