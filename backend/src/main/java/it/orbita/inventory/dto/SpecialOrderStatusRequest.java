package it.orbita.inventory.dto;

import jakarta.validation.constraints.NotNull;

import it.orbita.inventory.model.SpecialOrderStatus;

public record SpecialOrderStatusRequest(@NotNull SpecialOrderStatus status) {}
