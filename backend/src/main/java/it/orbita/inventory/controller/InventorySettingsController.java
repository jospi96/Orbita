package it.orbita.inventory.controller;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.inventory.dto.InventorySettingsRequest;
import it.orbita.inventory.dto.InventorySettingsResponse;
import it.orbita.inventory.service.InventorySettingsService;
import it.orbita.shared.web.ApiPaths;

/** Impostazioni di magazzino: durata delle prenotazioni e spedizioni divise. */
@RestController
@RequestMapping(ApiPaths.INVENTORY + "/settings")
@Tag(name = "Magazzino - Impostazioni")
@PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
class InventorySettingsController {

    private final InventorySettingsService settings;

    InventorySettingsController(InventorySettingsService settings) {
        this.settings = settings;
    }

    @GetMapping
    @Operation(summary = "Legge le impostazioni di magazzino")
    InventorySettingsResponse get() {
        return settings.get();
    }

    @PutMapping
    @Operation(summary = "Modifica le impostazioni di magazzino")
    InventorySettingsResponse update(@Valid @RequestBody InventorySettingsRequest request) {
        return settings.update(request);
    }
}
