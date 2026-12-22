package it.orbita.workforce.dto;

import java.util.UUID;

/** Lavoro a cui collegare una spesa, per esempio una commessa. */
public record WorkTarget(UUID id, String label) {}
