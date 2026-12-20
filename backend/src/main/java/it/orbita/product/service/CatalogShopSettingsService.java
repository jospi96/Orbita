package it.orbita.product.service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/** Dati del catalogo che servono solo alla vetrina: prezzi fissi per valuta e nomi delle categorie per lingua. */
public interface CatalogShopSettingsService {

    /** Prezzi fissati a mano per la variante, per codice valuta (es. USD). */
    Map<String, BigDecimal> fixedPrices(UUID variantId);

    /** Sostituisce i prezzi fissi; le valute non indicate usano il cambio del giorno. */
    Map<String, BigDecimal> replaceFixedPrices(UUID variantId, Map<String, BigDecimal> prices);

    Map<String, String> categoryNames(UUID categoryId);

    /** Sostituisce i nomi della categoria nelle lingue attive del catalogo. */
    Map<String, String> replaceCategoryNames(UUID categoryId, Map<String, String> names);
}
