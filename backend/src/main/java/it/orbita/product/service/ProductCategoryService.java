package it.orbita.product.service;

import java.util.List;
import java.util.UUID;

import it.orbita.product.dto.ProductCategoryRequest;
import it.orbita.product.dto.ProductCategoryResponse;

/** Albero delle categorie del catalogo. */
public interface ProductCategoryService {

    /** Tutte le categorie, ognuna con il suo percorso, ordinate per percorso. */
    List<ProductCategoryResponse> list();

    ProductCategoryResponse create(ProductCategoryRequest request);

    ProductCategoryResponse update(UUID id, ProductCategoryRequest request);

    /** Cancella una categoria senza sottocategorie e la toglie dai prodotti. */
    void delete(UUID id);
}
