package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.DiscountRuleKind;
import it.orbita.ecommerce.model.DiscountType;

/**
 * Regola automatica. Con {@code SPEND_THRESHOLD} servono {@code type}, {@code amount} (se non e' la
 * spedizione gratuita) e {@code minSubtotal} in euro; con {@code BUY_X_PAY_Y} servono
 * {@code buyQuantity} e {@code payQuantity}. Senza prodotti ne' categorie vale per tutto il catalogo.
 */
public record DiscountRuleDto(
        @Nullable UUID id,
        @NotBlank @Size(max = 100) String name,
        @NotNull DiscountRuleKind kind,
        @Nullable DiscountType type,

        @Nullable @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal amount,

        @Nullable @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal minSubtotal,

        @Nullable Integer buyQuantity,
        @Nullable Integer payQuantity,
        @NotNull @Size(max = 500) Set<@NotNull UUID> productIds,
        @NotNull @Size(max = 200) Set<@NotNull UUID> categoryIds,
        @Nullable Instant startsAt,
        @Nullable Instant endsAt,
        int position,
        boolean active) {}
