package it.orbita.inventory.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

public record SupplierRequest(
        @NotBlank @Size(max = 150) String name,
        @Email @Size(max = 200) @Nullable String email,
        @Size(max = 50) @Nullable String phone,
        @Size(max = 30) @Nullable String vatNumber,
        @Size(max = 1000) @Nullable String notes,
        boolean active) {}
