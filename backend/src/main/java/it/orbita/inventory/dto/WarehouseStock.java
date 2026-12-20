package it.orbita.inventory.dto;

import java.util.UUID;

/** Giacenza di una variante in un magazzino: presenti e bloccati da prenotazioni valide. */
public record WarehouseStock(UUID warehouseId, int onHand, int reserved) {}
