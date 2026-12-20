package it.orbita.product.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Variante in vendita: prezzo in euro IVA inclusa, prezzi fissi per valuta, scelte che la descrivono e peso in grammi. */
public record PublicVariant(
        UUID id,
        String code,
        BigDecimal price,
        Map<String, BigDecimal> fixedPrices,
        List<PublicOption> options,
        @Nullable Integer weightGrams) {}
