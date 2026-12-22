package it.orbita.workforce.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Gli articoli che le persone possono chiedere: sostituiscono quelli di prima. */
public record EquipmentCatalogRequest(
        @NotNull @Size(max = 500) List<@NotNull UUID> variantIds) {}
