package it.orbita.integration.dto.api;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Cambia solo i campi presenti. Il prezzo e' in euro, IVA inclusa. */
public record ApiVariantUpdate(
        @Nullable @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal price,

        @Nullable Boolean active,
        @Nullable @Size(max = 64) String barcode) {}
