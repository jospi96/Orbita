package it.orbita.product.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import it.orbita.product.dto.PublicCategory;
import it.orbita.product.dto.PublicFilters;
import it.orbita.product.dto.PublicProduct;
import it.orbita.product.dto.PublicProductPage;
import it.orbita.product.dto.PublicSearch;

/** Lettura del catalogo per la vetrina: solo i prodotti pubblicati online e le loro varianti attive. */
public interface PublicCatalogService {

    List<PublicCategory> categories(String language);

    PublicFilters filters();

    PublicProductPage search(PublicSearch search);

    Optional<PublicProduct> findByCode(String code, String language);

    /** Prodotti pubblicati per id, nell'ordine richiesto (i non pubblicati vengono ignorati). */
    List<PublicProduct> findAll(List<UUID> productIds, String language);

    /** Prodotto pubblicato a cui appartiene la variante, se la variante e' attiva. */
    Optional<PublicProduct> findByVariant(UUID variantId, String language);
}
