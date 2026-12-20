package it.orbita.product.service;

import it.orbita.product.dto.CatalogSettingsRequest;
import it.orbita.product.dto.CatalogSettingsResponse;

/** Lingue del catalogo: senza configurazione vale solo l'italiano. */
public interface CatalogSettingsService {

    CatalogSettingsResponse get();

    CatalogSettingsResponse update(CatalogSettingsRequest request);
}
