package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Riga d'ordine; senza variante e' un articolo fuori catalogo venduto con un preventivo. */
public record OrderLineResponse(
        @Nullable UUID variantId,
        String productCode,
        String variantCode,
        String title,
        @Nullable String label,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        BigDecimal vatRate) {}
