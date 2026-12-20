package it.orbita.product.dto;

import java.util.List;
import java.util.UUID;

/** Attributo con i suoi valori, nell'ordine di visualizzazione. */
public record ProductAttributeResponse(UUID id, String name, int sortOrder, List<AttributeValueResponse> values) {}
