package it.orbita.product.service;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.dto.GenerateVariantsRequest;
import it.orbita.product.dto.NewVariantRequest;
import it.orbita.product.dto.ProductPageResponse;
import it.orbita.product.dto.ProductRequest;
import it.orbita.product.dto.ProductResponse;
import it.orbita.product.dto.ProductStatusRequest;
import it.orbita.product.dto.VariantRequest;
import it.orbita.product.dto.VariantResponse;
import it.orbita.product.model.ProductStatus;

/** Prodotti e varianti dell'azienda corrente. */
public interface ProductService {

    /** Ricerca per codice o titolo, con filtri facoltativi; {@code page} parte da 0. */
    ProductPageResponse search(
            @Nullable String query, @Nullable ProductStatus status, @Nullable UUID categoryId, int page, int size);

    ProductResponse get(UUID id);

    ProductResponse create(ProductRequest request);

    /** Modifica i dati del prodotto; prezzo e codice a barre della richiesta valgono solo alla creazione. */
    ProductResponse update(UUID id, ProductRequest request);

    /** Pubblica o rimette in bozza; per pubblicare serve almeno una variante attiva. */
    ProductResponse changeStatus(UUID id, ProductStatusRequest request);

    ProductResponse generateVariants(UUID productId, GenerateVariantsRequest request);

    /** Aggiunge una variante con i valori indicati (uno per attributo del prodotto). */
    VariantResponse addVariant(UUID productId, NewVariantRequest request);

    VariantResponse updateVariant(UUID productId, UUID variantId, VariantRequest request);
}
