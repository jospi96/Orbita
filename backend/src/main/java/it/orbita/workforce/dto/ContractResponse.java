package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Contratto di una persona.
 *
 * @param current vero se vale oggi
 * @param seniorityFrom da quando conta l'anzianita', se non dal primo contratto
 * @param seniority scatti di oggi a tempo pieno, solo nel contratto in corso
 */
public record ContractResponse(
        UUID id,
        LocalDate startsOn,
        @Nullable LocalDate endsOn,
        boolean current,
        @Nullable UUID agreementId,
        @Nullable String agreementName,
        @Nullable String level,
        BigDecimal partTimePercent,
        BigDecimal basePay,
        BigDecimal seniorityPay,
        BigDecimal superminimum,
        @Nullable BigDecimal dailyRate,
        @Nullable LocalDate seniorityFrom,
        @Nullable SeniorityStatus seniority) {}
