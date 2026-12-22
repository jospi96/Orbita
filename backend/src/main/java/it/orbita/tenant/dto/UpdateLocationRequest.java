package it.orbita.tenant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Nome e indirizzo della sede; gli orari si cambiano a parte. */
public record UpdateLocationRequest(
        @NotBlank @Size(max = 200) String name,
        @Nullable @Size(max = 300) String address) {}
