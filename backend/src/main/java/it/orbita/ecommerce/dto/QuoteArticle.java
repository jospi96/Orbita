package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Articolo del catalogo da mettere in un preventivo, anche se non e' pubblicato online.
 *
 * @param price prezzo di vendita nella valuta del preventivo, IVA inclusa
 * @param available pezzi disponibili online; nullo se la giacenza non si segue
 * @param averageCost costo medio ponderato in euro, se si conosce
 */
public record QuoteArticle(
        UUID variantId,
        String code,
        String title,
        String label,
        BigDecimal price,
        BigDecimal vatRate,
        boolean physical,
        @Nullable Integer available,
        @Nullable BigDecimal averageCost) {}
