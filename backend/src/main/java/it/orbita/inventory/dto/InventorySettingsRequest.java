package it.orbita.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Durata della prenotazione al checkout e addebito delle spedizioni divise. */
public record InventorySettingsRequest(@Min(1) @Max(240) int reservationMinutes, boolean chargeSplitShipments) {}
