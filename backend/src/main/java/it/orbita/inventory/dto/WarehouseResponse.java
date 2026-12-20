package it.orbita.inventory.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record WarehouseResponse(
        UUID id, String name, @Nullable String address, boolean sellOnline, int priority, boolean active) {}
