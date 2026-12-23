package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record AgreementResponse(
        UUID id,
        String name,
        int monthsPerYear,
        BigDecimal hourlyDivisor,
        BigDecimal weeklyHours,
        BigDecimal leaveHours,
        BigDecimal permitHours,
        @Nullable LocalDate expiresOn,
        @Nullable String notes,
        List<AgreementMinimumDto> minimums,
        @Nullable SeniorityRuleDto seniority) {}
