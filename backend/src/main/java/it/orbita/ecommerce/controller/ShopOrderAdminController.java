package it.orbita.ecommerce.controller;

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

import it.orbita.ecommerce.dto.OrderPageResponse;
import it.orbita.ecommerce.dto.OrderQuery;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.PickupPointRequest;
import it.orbita.ecommerce.dto.PickupPointResponse;
import it.orbita.ecommerce.dto.ShippingZoneRequest;
import it.orbita.ecommerce.dto.ShippingZoneResponse;
import it.orbita.ecommerce.model.OrderChannel;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.ecommerce.service.OrderAdminService;
import it.orbita.ecommerce.service.ShippingAdminService;
import it.orbita.shared.web.ApiPaths;

/** Spedizioni, punti di ritiro e ordini del negozio (Admin/Manager con STOREFRONT_MANAGE). */
@RestController
@RequestMapping(ApiPaths.SHOP_ADMIN)
@Tag(name = "Negozio online - Ordini e spedizioni")
@PreAuthorize("hasAuthority('STOREFRONT_MANAGE')")
class ShopOrderAdminController {

    private final ShippingAdminService shipping;
    private final OrderAdminService orders;

    ShopOrderAdminController(ShippingAdminService shipping, OrderAdminService orders) {
        this.shipping = shipping;
        this.orders = orders;
    }

    @GetMapping("/shipping-zones")
    @Operation(summary = "Zone di spedizione con le loro tariffe")
    List<ShippingZoneResponse> zones() {
        return shipping.zones();
    }

    @PostMapping("/shipping-zones")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea una zona di spedizione con le sue tariffe")
    ShippingZoneResponse createZone(@Valid @RequestBody ShippingZoneRequest request) {
        return shipping.createZone(request);
    }

    @PutMapping("/shipping-zones/{id}")
    @Operation(
            summary = "Modifica una zona e le sue tariffe (le tariffe senza id sono nuove, quelle assenti si tolgono)")
    ShippingZoneResponse updateZone(@PathVariable UUID id, @Valid @RequestBody ShippingZoneRequest request) {
        return shipping.updateZone(id, request);
    }

    @DeleteMapping("/shipping-zones/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina una zona di spedizione")
    void deleteZone(@PathVariable UUID id) {
        shipping.deleteZone(id);
    }

    @GetMapping("/pickup-points")
    @Operation(summary = "Punti di ritiro")
    List<PickupPointResponse> pickupPoints() {
        return shipping.pickupPoints();
    }

    @PostMapping("/pickup-points")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un punto di ritiro in un magazzino")
    PickupPointResponse createPickupPoint(@Valid @RequestBody PickupPointRequest request) {
        return shipping.createPickupPoint(request);
    }

    @PutMapping("/pickup-points/{id}")
    @Operation(summary = "Modifica un punto di ritiro")
    PickupPointResponse updatePickupPoint(@PathVariable UUID id, @Valid @RequestBody PickupPointRequest request) {
        return shipping.updatePickupPoint(id, request);
    }

    @DeleteMapping("/pickup-points/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un punto di ritiro")
    void deletePickupPoint(@PathVariable UUID id) {
        shipping.deletePickupPoint(id);
    }

    @GetMapping("/orders")
    @PreAuthorize("hasAuthority('ORDERS_MANAGE')")
    @Operation(summary = "Ordini dal piu' recente, filtrabili per stato, origine e per numero, email o cognome")
    OrderPageResponse orders(
            @RequestParam(required = false) @Nullable OrderStatus status,
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(required = false) @Nullable OrderChannel channel,
            @RequestParam(required = false) @Nullable String marketplace,
            @RequestParam(defaultValue = "false") boolean toComplete,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return orders.search(new OrderQuery(status, q, channel, marketplace, toComplete), page, size);
    }

    @GetMapping("/orders/{id}")
    @PreAuthorize("hasAuthority('ORDERS_MANAGE')")
    @Operation(summary = "Dettaglio di un ordine")
    OrderResponse order(@PathVariable UUID id) {
        return orders.get(id);
    }

    @PostMapping("/orders/{id}/payment")
    @PreAuthorize("hasAuthority('ORDERS_MANAGE')")
    @Operation(summary = "Segna come arrivato il pagamento (es. bonifico): la merce prenotata si scarica")
    OrderResponse markPaid(@PathVariable UUID id) {
        return orders.markPaid(id);
    }

    @PostMapping("/orders/{id}/cancel")
    @PreAuthorize("hasAuthority('ORDERS_MANAGE')")
    @Operation(summary = "Annulla un ordine non ancora partito: la merce torna disponibile e l'incassato si rimborsa")
    OrderResponse cancel(@PathVariable UUID id) {
        return orders.cancel(id);
    }
}
