package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Condizioni economiche da una data. Per i dipendenti servono contratto nazionale, livello e paga base;
 * per gli esterni solo {@code dailyRate}. Gli importi mensili sono lordi e a tempo pieno.
 */
public record ContractRequest(
        @NotNull LocalDate startsOn,
        @Nullable LocalDate endsOn,
        @Nullable UUID agreementId,
        @Nullable @Size(max = 20) String level,

        @Nullable @DecimalMin("1") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
        BigDecimal partTimePercent,

        @Nullable @DecimalMin("0.01") @Digits(integer = 8, fraction = 2)
        BigDecimal basePay,

        @Nullable @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal seniorityPay,

        @Nullable @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal superminimum,

        @Nullable @DecimalMin("0.01") @Digits(integer = 8, fraction = 2)
        BigDecimal dailyRate,

        @Nullable LocalDate seniorityFrom) {}
