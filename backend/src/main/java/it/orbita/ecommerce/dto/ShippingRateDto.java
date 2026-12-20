package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.ShippingRateBasis;

/**
 * Tariffa di una zona, in euro IVA inclusa. Con base peso gli estremi sono grammi, con base importo
 * euro di prodotti; il minimo e' compreso, il massimo escluso. Senza id e' una tariffa nuova.
 */
public record ShippingRateDto(
        @Nullable UUID id,
        @NotBlank @Size(max = 100) String name,
        @NotNull ShippingRateBasis basis,

        @Nullable @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal minValue,

        @Nullable @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal maxValue,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal price,

        @Nullable @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal freeAbove,

        int position,
        boolean active) {}
