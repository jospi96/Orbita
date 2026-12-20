package it.orbita.product.dto;

import java.util.UUID;

/** Un valore scelto per una variante, es. Taglia = M. */
public record PublicOption(UUID attributeId, String attribute, UUID valueId, String value) {}
