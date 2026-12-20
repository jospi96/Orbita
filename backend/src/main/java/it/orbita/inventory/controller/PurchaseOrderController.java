package it.orbita.inventory.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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

import it.orbita.inventory.dto.ExportFile;
import it.orbita.inventory.dto.FromReorderRequest;
import it.orbita.inventory.dto.PurchaseOrderRequest;
import it.orbita.inventory.dto.PurchaseOrderResponse;
import it.orbita.inventory.dto.ReceiptRequest;
import it.orbita.inventory.model.PurchaseOrderStatus;
import it.orbita.inventory.service.PurchaseOrderService;
import it.orbita.shared.web.ApiPaths;

/** Ordini ai fornitori e carico della merce arrivata. */
@RestController
@RequestMapping(ApiPaths.INVENTORY + "/purchase-orders")
@Tag(name = "Magazzino - Ordini ai fornitori")
@PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
class PurchaseOrderController {

    private final PurchaseOrderService orders;

    PurchaseOrderController(PurchaseOrderService orders) {
        this.orders = orders;
    }

    @GetMapping
    @Operation(summary = "Elenca gli ordini ai fornitori, dal piu' recente")
    List<PurchaseOrderResponse> list(@RequestParam(required = false) @Nullable PurchaseOrderStatus status) {
        return orders.list(status);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Legge un ordine al fornitore")
    PurchaseOrderResponse get(@PathVariable UUID id) {
        return orders.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un ordine in bozza")
    PurchaseOrderResponse create(@Valid @RequestBody PurchaseOrderRequest request) {
        return orders.create(request);
    }

    @PostMapping("/from-reorder")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea una bozza con le quantita' suggerite dal riordino per un fornitore")
    PurchaseOrderResponse fromReorder(@Valid @RequestBody FromReorderRequest request) {
        return orders.fromReorder(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica un ordine in bozza")
    PurchaseOrderResponse update(@PathVariable UUID id, @Valid @RequestBody PurchaseOrderRequest request) {
        return orders.update(id, request);
    }

    @PostMapping("/{id}/send")
    @Operation(summary = "Segna l'ordine come inviato al fornitore")
    PurchaseOrderResponse send(@PathVariable UUID id) {
        return orders.send(id);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Annulla l'ordine")
    PurchaseOrderResponse cancel(@PathVariable UUID id) {
        return orders.cancel(id);
    }

    @PostMapping("/{id}/receipts")
    @Operation(summary = "Carica in magazzino la merce arrivata, anche parziale")
    PurchaseOrderResponse receive(@PathVariable UUID id, @Valid @RequestBody ReceiptRequest request) {
        return orders.receive(id, request);
    }

    @GetMapping(value = "/{id}/csv", produces = "text/csv")
    @Operation(summary = "File CSV dell'ordine nel formato del fornitore")
    ResponseEntity<byte[]> csv(@PathVariable UUID id) {
        ExportFile file = orders.exportCsv(id);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(file.fileName())
                                .build()
                                .toString())
                .body(file.content().getBytes(StandardCharsets.UTF_8));
    }
}
