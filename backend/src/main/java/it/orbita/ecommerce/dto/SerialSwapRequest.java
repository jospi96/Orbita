package it.orbita.ecommerce.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SerialSwapRequest(
        @NotNull UUID variantId,
        @NotBlank @Size(max = 100) String current,
        @NotBlank @Size(max = 100) String replacement) {}
