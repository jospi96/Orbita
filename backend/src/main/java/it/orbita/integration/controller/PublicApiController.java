package it.orbita.integration.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.ecommerce.dto.ShipmentRequest;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.integration.dto.api.ApiOrder;
import it.orbita.integration.dto.api.ApiOrderSummary;
import it.orbita.integration.dto.api.ApiPage;
import it.orbita.integration.dto.api.ApiProduct;
import it.orbita.integration.dto.api.ApiProductSummary;
import it.orbita.integration.dto.api.ApiStock;
import it.orbita.integration.dto.api.ApiStockUpdate;
import it.orbita.integration.dto.api.ApiVariantUpdate;
import it.orbita.integration.dto.api.ApiWarehouse;
import it.orbita.integration.service.PublicApiService;
import it.orbita.product.model.ProductStatus;
import it.orbita.shared.web.ApiPaths;

/**
 * API pubblica per i programmi dell'azienda (gestionale, magazzino, statistiche). La chiave e i suoi
 * permessi si controllano prima, nella catena di sicurezza dedicata. Il contratto e' versionato nel
 * percorso: qui si possono aggiungere campi, non toglierli o cambiarne il senso.
 */
@RestController
@RequestMapping(ApiPaths.PUBLIC_API)
@Tag(name = "API pubblica")
class PublicApiController {

    private final PublicApiService api;

    PublicApiController(PublicApiService api) {
        this.api = api;
    }

    @GetMapping("/products")
    @Operation(summary = "Prodotti per codice o titolo")
    ApiPage<ApiProductSummary> products(
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(required = false) @Nullable ProductStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return api.products(q, status, page, size);
    }

    @GetMapping("/products/{id}")
    @Operation(summary = "Un prodotto con testi e varianti")
    ApiProduct product(@PathVariable UUID id) {
        return api.product(id);
    }

    @PatchMapping("/variants/{id}")
    @Operation(summary = "Cambia prezzo, codice a barre o vendita di una variante")
    ApiProduct.Variant updateVariant(@PathVariable UUID id, @Valid @RequestBody ApiVariantUpdate request) {
        return api.updateVariant(id, request);
    }

    @GetMapping("/warehouses")
    @Operation(summary = "Magazzini")
    List<ApiWarehouse> warehouses() {
        return api.warehouses();
    }

    @GetMapping("/stock")
    @Operation(summary = "Giacenze per variante, cercando per codice o titolo")
    ApiPage<ApiStock> stock(
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return api.stock(q, page, size);
    }

    @GetMapping("/stock/{variantId}")
    @Operation(summary = "Giacenza di una variante")
    ApiStock stockOf(@PathVariable UUID variantId) {
        return api.stockOf(variantId);
    }

    @PutMapping("/stock/{variantId}")
    @Operation(summary = "Scrive la giacenza contata in un magazzino")
    ApiStock updateStock(@PathVariable UUID variantId, @Valid @RequestBody ApiStockUpdate request) {
        return api.updateStock(variantId, request);
    }

    @GetMapping("/orders")
    @Operation(summary = "Ordini dal piu' recente, per stato, numero o cliente")
    ApiPage<ApiOrderSummary> orders(
            @RequestParam(required = false) @Nullable OrderStatus status,
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return api.orders(status, q, page, size);
    }

    @GetMapping("/orders/{id}")
    @Operation(summary = "Un ordine completo")
    ApiOrder order(@PathVariable UUID id) {
        return api.order(id);
    }

    @PostMapping("/orders/{id}/shipments")
    @Operation(summary = "Segna una spedizione e avvisa il cliente")
    ApiOrder ship(@PathVariable UUID id, @Valid @RequestBody ShipmentRequest request) {
        return api.ship(id, request);
    }
}
