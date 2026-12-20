package it.orbita.inventory.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.model.SerialStatus;

public record SerialResponse(
        UUID id,
        String serial,
        UUID warehouseId,
        String warehouseName,
        SerialStatus status,
        @Nullable String reference) {}
