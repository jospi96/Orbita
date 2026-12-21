package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.DiscountType;

/**
 * Codice sconto: percentuale (1-100), importo in euro IVA inclusa o spedizione gratuita, con spesa
 * minima, validita' e utilizzi massimi facoltativi. {@code uses} conta gli ordini non annullati.
 */
public record DiscountCodeDto(
        @Nullable UUID id,
        @NotBlank @Size(max = 50) String code,
        @Nullable @Size(max = 200) String description,
        @NotNull DiscountType type,

        @Nullable @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal amount,

        @Nullable @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal minSubtotal,

        @Nullable Instant startsAt,
        @Nullable Instant endsAt,
        @Nullable @Min(1) Integer maxUses,
        @Nullable @Min(1) Integer maxUsesPerCustomer,
        boolean active,
        long uses) {}
