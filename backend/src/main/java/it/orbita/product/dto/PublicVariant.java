package it.orbita.product.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Variante in vendita: prezzo in euro IVA inclusa, prezzi fissi per valuta e scelte che la descrivono. */
public record PublicVariant(
        UUID id, String code, BigDecimal price, Map<String, BigDecimal> fixedPrices, List<PublicOption> options) {}
