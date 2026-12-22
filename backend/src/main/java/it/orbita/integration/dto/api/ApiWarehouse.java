package it.orbita.integration.dto.api;

import java.util.UUID;

/** Magazzino; {@code sellOnline} dice se la sua merce si vende nel negozio. */
public record ApiWarehouse(UUID id, String name, boolean sellOnline, boolean active) {}
