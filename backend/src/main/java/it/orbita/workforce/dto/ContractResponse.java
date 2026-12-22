package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** @param current vero se vale oggi */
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
        @Nullable BigDecimal dailyRate) {}
