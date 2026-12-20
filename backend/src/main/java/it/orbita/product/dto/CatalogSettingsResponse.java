package it.orbita.product.dto;

import java.util.List;

/** Lingue del catalogo: la predefinita e' la prima della lista. */
public record CatalogSettingsResponse(String defaultLanguage, List<String> languages) {}
