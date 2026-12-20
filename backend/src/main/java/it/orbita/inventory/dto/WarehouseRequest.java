package it.orbita.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Dati di un magazzino; {@code priority} piu' bassa = si preleva prima. */
public record WarehouseRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 300) @Nullable String address,
        boolean sellOnline,
        @Min(0) @Max(1000) int priority,
        boolean active) {}
