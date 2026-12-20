package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Punto di ritiro in un magazzino dell'azienda, con costo in euro IVA inclusa (zero se gratuito). */
public record PickupPointRequest(
        @NotNull UUID warehouseId,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 300) String address,
        @Nullable @Size(max = 500) String openingHours,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal fee,

        int position,
        boolean active) {}
