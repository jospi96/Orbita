package it.orbita.product.dto;

import jakarta.validation.constraints.NotNull;

import it.orbita.product.model.ProductStatus;

public record ProductStatusRequest(@NotNull ProductStatus status) {}
