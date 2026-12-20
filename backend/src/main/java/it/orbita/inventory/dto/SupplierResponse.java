package it.orbita.inventory.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record SupplierResponse(
        UUID id,
        String name,
        @Nullable String email,
        @Nullable String phone,
        @Nullable String vatNumber,
        @Nullable String notes,
        boolean active) {}
