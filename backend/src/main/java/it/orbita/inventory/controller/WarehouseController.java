package it.orbita.inventory.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.inventory.dto.WarehouseRequest;
import it.orbita.inventory.dto.WarehouseResponse;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.shared.web.ApiPaths;

/** Magazzini dell'azienda (Admin/Manager con INVENTORY_MANAGE). */
@RestController
@RequestMapping(ApiPaths.INVENTORY + "/warehouses")
@Tag(name = "Magazzino - Magazzini")
@PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
class WarehouseController {

    private final WarehouseService warehouses;

    WarehouseController(WarehouseService warehouses) {
        this.warehouses = warehouses;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('INVENTORY_MANAGE', 'STOREFRONT_MANAGE', 'ORDERS_MANAGE')")
    @Operation(summary = "Elenca i magazzini in ordine di priorita'")
    List<WarehouseResponse> list() {
        return warehouses.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un magazzino")
    WarehouseResponse create(@Valid @RequestBody WarehouseRequest request) {
        return warehouses.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica un magazzino (anche vendita online, priorita' e attivo)")
    WarehouseResponse update(@PathVariable UUID id, @Valid @RequestBody WarehouseRequest request) {
        return warehouses.update(id, request);
    }
}
