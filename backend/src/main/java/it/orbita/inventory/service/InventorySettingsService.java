package it.orbita.inventory.service;

import it.orbita.inventory.dto.InventorySettingsRequest;
import it.orbita.inventory.dto.InventorySettingsResponse;

/** Impostazioni di magazzino dell'azienda corrente. */
public interface InventorySettingsService {

    InventorySettingsResponse get();

    InventorySettingsResponse update(InventorySettingsRequest request);
}
