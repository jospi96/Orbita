package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

public record ShipmentRequest(
        @Nullable @Size(max = 100) String carrier,
        @Nullable @Size(max = 100) String trackingNumber,

        @Nullable @Size(max = 500) @Pattern(regexp = "https?://.+", message = "deve iniziare con http:// o https://")
        String trackingUrl) {}
