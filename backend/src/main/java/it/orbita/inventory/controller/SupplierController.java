package it.orbita.inventory.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.inventory.dto.OrderFormatRequest;
import it.orbita.inventory.dto.OrderFormatResponse;
import it.orbita.inventory.dto.SupplierItemRequest;
import it.orbita.inventory.dto.SupplierItemResponse;
import it.orbita.inventory.dto.SupplierRequest;
import it.orbita.inventory.dto.SupplierResponse;
import it.orbita.inventory.service.SupplierService;
import it.orbita.shared.web.ApiPaths;

/** Fornitori e loro articoli (Admin/Manager con INVENTORY_MANAGE). */
@RestController
@RequestMapping(ApiPaths.INVENTORY + "/suppliers")
@Tag(name = "Magazzino - Fornitori")
@PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
class SupplierController {

    private final SupplierService suppliers;

    SupplierController(SupplierService suppliers) {
        this.suppliers = suppliers;
    }

    @GetMapping
    @Operation(summary = "Elenca i fornitori")
    List<SupplierResponse> list() {
        return suppliers.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un fornitore")
    SupplierResponse create(@Valid @RequestBody SupplierRequest request) {
        return suppliers.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica un fornitore")
    SupplierResponse update(@PathVariable UUID id, @Valid @RequestBody SupplierRequest request) {
        return suppliers.update(id, request);
    }

    @GetMapping("/items")
    @Operation(summary = "Articoli di un fornitore o fornitori di una variante")
    List<SupplierItemResponse> items(
            @RequestParam(required = false) @Nullable UUID supplierId,
            @RequestParam(required = false) @Nullable UUID variantId) {
        return suppliers.items(supplierId, variantId);
    }

    @PutMapping("/items")
    @Operation(summary = "Crea o aggiorna l'articolo di un fornitore per una variante")
    SupplierItemResponse saveItem(@Valid @RequestBody SupplierItemRequest request) {
        return suppliers.saveItem(request);
    }

    @DeleteMapping("/items/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Toglie un articolo dal fornitore")
    void deleteItem(@PathVariable UUID id) {
        suppliers.deleteItem(id);
    }

    @GetMapping("/{id}/order-format")
    @Operation(summary = "Formato del file d'ordine del fornitore")
    OrderFormatResponse orderFormat(@PathVariable UUID id) {
        return suppliers.orderFormat(id);
    }

    @PutMapping("/{id}/order-format")
    @Operation(summary = "Sceglie colonne, separatore e decimali del file d'ordine del fornitore")
    OrderFormatResponse saveOrderFormat(@PathVariable UUID id, @Valid @RequestBody OrderFormatRequest request) {
        return suppliers.saveOrderFormat(id, request);
    }
}
