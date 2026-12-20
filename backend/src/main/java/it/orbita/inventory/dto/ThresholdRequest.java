package it.orbita.inventory.dto;

import jakarta.validation.constraints.Min;

import org.jspecify.annotations.Nullable;

/** Soglia di riordino di una variante; nulla per toglierla. */
public record ThresholdRequest(@Min(0) @Nullable Integer reorderThreshold) {}
