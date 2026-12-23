package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Contratto nazionale applicato dall'azienda; le ore annue sono a tempo pieno.
 *
 * @param permitHours permessi annui, comprese le ex festivita'
 */
public record AgreementRequest(
        @NotBlank @Size(max = 150) String name,
        @NotNull @Min(12) @Max(16) Integer monthsPerYear,

        @NotNull @DecimalMin("1") @Digits(integer = 4, fraction = 2)
        BigDecimal hourlyDivisor,

        @NotNull @DecimalMin("1") @DecimalMax("48") @Digits(integer = 2, fraction = 2)
        BigDecimal weeklyHours,

        @NotNull @DecimalMin("0") @DecimalMax("600") @Digits(integer = 3, fraction = 2)
        BigDecimal leaveHours,

        @NotNull @DecimalMin("0") @DecimalMax("400") @Digits(integer = 3, fraction = 2)
        BigDecimal permitHours,

        @Nullable LocalDate expiresOn,
        @Nullable @Size(max = 1000) String notes,
        @NotEmpty @Size(max = 500) List<@Valid @NotNull AgreementMinimumDto> minimums,
        @Nullable @Valid SeniorityRuleDto seniority) {}
