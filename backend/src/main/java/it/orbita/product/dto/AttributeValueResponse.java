package it.orbita.product.dto;

import java.util.UUID;

public record AttributeValueResponse(UUID id, UUID attributeId, String value, int sortOrder) {}
