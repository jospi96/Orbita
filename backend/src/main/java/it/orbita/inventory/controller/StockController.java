package it.orbita.inventory.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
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

import it.orbita.inventory.dto.InventorySummaryResponse;
import it.orbita.inventory.dto.LotResponse;
import it.orbita.inventory.dto.MovementPageResponse;
import it.orbita.inventory.dto.MovementRequest;
import it.orbita.inventory.dto.MovementResponse;
import it.orbita.inventory.dto.SerialResponse;
import it.orbita.inventory.dto.StockPageResponse;
import it.orbita.inventory.dto.StockPolicyRequest;
import it.orbita.inventory.dto.StockPolicyResponse;
import it.orbita.inventory.dto.StockRowResponse;
import it.orbita.inventory.dto.ThresholdRequest;
import it.orbita.inventory.dto.TransferRequest;
import it.orbita.inventory.service.StockService;
import it.orbita.shared.web.ApiPaths;

/** Giacenze, movimenti e regole di magazzino (Admin/Manager con INVENTORY_MANAGE). */
@RestController
@RequestMapping(ApiPaths.INVENTORY)
@Tag(name = "Magazzino - Giacenze")
@PreAuthorize("hasAuthority('INVENTORY_MANAGE')")
class StockController {

    private final StockService stock;

    StockController(StockService stock) {
        this.stock = stock;
    }

    @GetMapping("/stock")
    @Operation(summary = "Situazione di magazzino per variante, con ricerca per codice o titolo")
    StockPageResponse overview(
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return stock.overview(q, page, size);
    }

    @GetMapping("/summary")
    @Operation(summary = "Valore del magazzino e varianti sotto scorta")
    InventorySummaryResponse summary() {
        return stock.summary();
    }

    @GetMapping("/movements")
    @Operation(summary = "Storico dei movimenti, dal piu' recente")
    MovementPageResponse movements(
            @RequestParam(required = false) @Nullable UUID variantId,
            @RequestParam(required = false) @Nullable UUID warehouseId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return stock.movements(variantId, warehouseId, page, size);
    }

    @PostMapping("/movements")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra un carico, un reso o una rettifica inventariale")
    MovementResponse record(@Valid @RequestBody MovementRequest request) {
        return stock.record(request);
    }

    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Trasferisce merce tra due magazzini")
    List<MovementResponse> transfer(@Valid @RequestBody TransferRequest request) {
        return stock.transfer(request);
    }

    @PutMapping("/policies/{productId}")
    @Operation(summary = "Regole di magazzino di un prodotto: giacenza seguita e vendita sotto zero")
    StockPolicyResponse updatePolicy(@PathVariable UUID productId, @Valid @RequestBody StockPolicyRequest request) {
        return stock.updatePolicy(productId, request);
    }

    @PutMapping("/items/{variantId}")
    @Operation(summary = "Soglia di riordino di una variante")
    StockRowResponse updateThreshold(@PathVariable UUID variantId, @Valid @RequestBody ThresholdRequest request) {
        return stock.updateThreshold(variantId, request);
    }

    @GetMapping("/lots")
    @Operation(summary = "Lotti con merce, anche solo quelli in scadenza entro tanti giorni")
    List<LotResponse> lots(
            @RequestParam(required = false) @Nullable UUID variantId,
            @RequestParam(required = false) @Nullable Integer expiringWithinDays) {
        return stock.lots(variantId, expiringWithinDays);
    }

    @GetMapping("/serials")
    @Operation(summary = "Numeri di serie di una variante")
    List<SerialResponse> serials(@RequestParam UUID variantId) {
        return stock.serials(variantId);
    }
}
