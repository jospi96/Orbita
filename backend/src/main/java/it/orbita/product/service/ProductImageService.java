package it.orbita.product.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.dto.ProductImageRequest;
import it.orbita.product.dto.ProductImageResponse;

/** Foto dei prodotti dell'azienda corrente. */
public interface ProductImageService {

    List<ProductImageResponse> list(UUID productId);

    /** Carica una foto (PNG, JPEG, WebP) in fondo all'elenco, con controllo di formato e dimensione. */
    ProductImageResponse add(UUID productId, @Nullable UUID variantId, @Nullable String filename, byte[] bytes);

    ProductImageResponse update(UUID productId, UUID imageId, ProductImageRequest request);

    void delete(UUID productId, UUID imageId);
}
