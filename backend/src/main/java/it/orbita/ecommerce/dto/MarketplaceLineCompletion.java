package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Riga di un ordine di un marketplace, completata dall'operatore.
 *
 * @param variantId prodotto venduto; nullo se non e' in catalogo
 * @param unitPrice prezzo di un pezzo, IVA inclusa
 * @param vatRate aliquota italiana; serve solo se il prodotto non e' in catalogo
 */
public record MarketplaceLineCompletion(
        @Nullable UUID variantId,
        @NotBlank @Size(max = 200) String title,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal unitPrice,

        @Nullable @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
        BigDecimal vatRate) {}
