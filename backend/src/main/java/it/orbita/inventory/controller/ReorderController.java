package it.orbita.inventory.controller;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.inventory.dto.ReorderResponse;
import it.orbita.inventory.dto.SpecialOrderResponse;
import it.orbita.inventory.dto.SpecialOrderStatusRequest;
import it.orbita.inventory.service.ReorderService;
import it.orbita.inventory.service.SpecialOrderService;
import it.orbita.shared.web.ApiPaths;

/** Report di riordino ed export CSV per fornitore. */
@RestController
@RequestMapping(ApiPaths.INVENTORY + "/reorder")
@Tag(name = "Magazzino - Riordino")
@PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
class ReorderController {

    private final ReorderService reorder;
    private final SpecialOrderService specialOrders;

    ReorderController(ReorderService reorder, SpecialOrderService specialOrders) {
        this.reorder = reorder;
        this.specialOrders = specialOrders;
    }

    @GetMapping
    @Operation(summary = "Varianti da riordinare, con copertura e quantita' suggerita")
    ReorderResponse report() {
        return reorder.report();
    }

    @PutMapping("/special-orders/{id}")
    @Operation(summary = "Segna un articolo fuori magazzino come ordinato, o lo rimette tra quelli da ordinare")
    SpecialOrderResponse changeSpecialOrder(
            @PathVariable UUID id, @Valid @RequestBody SpecialOrderStatusRequest request) {
        return specialOrders.changeStatus(id, request.status());
    }

    @GetMapping(value = "/csv", produces = "text/csv")
    @Operation(summary = "CSV del riordino di un fornitore (senza fornitore: varianti senza fornitore)")
    ResponseEntity<byte[]> csv(@RequestParam(required = false) @Nullable UUID supplierId) {
        byte[] body = reorder.csv(supplierId).getBytes(StandardCharsets.UTF_8);
        String name = "riordino-" + (supplierId == null ? "senza-fornitore" : supplierId) + ".csv";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(name).build().toString())
                .body(body);
    }
}
