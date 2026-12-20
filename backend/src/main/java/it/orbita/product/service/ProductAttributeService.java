package it.orbita.product.service;

import java.util.List;
import java.util.UUID;

import it.orbita.product.dto.AttributeValueRequest;
import it.orbita.product.dto.AttributeValueResponse;
import it.orbita.product.dto.ProductAttributeRequest;
import it.orbita.product.dto.ProductAttributeResponse;

/** Attributi personalizzati dell'azienda e loro valori. */
public interface ProductAttributeService {

    List<ProductAttributeResponse> list();

    ProductAttributeResponse create(ProductAttributeRequest request);

    ProductAttributeResponse update(UUID id, ProductAttributeRequest request);

    /** Cancella un attributo non usato da nessun prodotto, con i suoi valori. */
    void delete(UUID id);

    AttributeValueResponse addValue(UUID attributeId, AttributeValueRequest request);

    AttributeValueResponse updateValue(UUID attributeId, UUID valueId, AttributeValueRequest request);

    /** Cancella un valore non usato da nessuna variante. */
    void deleteValue(UUID attributeId, UUID valueId);
}
