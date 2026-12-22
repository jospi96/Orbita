package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Riga di preventivo, con importi nella valuta del preventivo e IVA inclusa. Senza {@code variantId} e'
 * una riga libera; con la variante codici, aliquota e tipo si prendono dal catalogo.
 *
 * @param shipping spedizione di tutta la riga
 * @param toOrder riga libera: al pagamento diventa un articolo da ordinare nel report di riordino
 * @param unitCost riga libera: costo di un pezzo in euro, per i margini
 */
public record QuoteLineRequest(
        @Nullable UUID variantId,
        @Nullable @Size(max = 64) String code,
        @NotBlank @Size(max = 200) String title,
        @Nullable @Size(max = 200) String label,
        @Min(1) @Max(99999) int quantity,

        @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal listPrice,

        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
        BigDecimal discountPercent,

        @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal shipping,

        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
        BigDecimal vatRate,

        boolean physical,
        boolean toOrder,

        @Nullable @DecimalMin("0") @Digits(integer = 8, fraction = 4)
        BigDecimal unitCost) {}
