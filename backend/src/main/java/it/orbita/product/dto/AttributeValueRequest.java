package it.orbita.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record AttributeValueRequest(
        @NotBlank @Size(max = 100) String value,
        @PositiveOrZero int sortOrder) {}
