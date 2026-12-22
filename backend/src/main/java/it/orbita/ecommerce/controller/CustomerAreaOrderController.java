package it.orbita.ecommerce.controller;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.customer.service.CustomerAccountService;
import it.orbita.ecommerce.dto.AccountOrderResponse;
import it.orbita.ecommerce.service.CustomerOrderService;
import it.orbita.shared.web.ApiPaths;

/** Ordini nell'area cliente aperta fuori dal negozio, per esempio dal sito del salone. */
@RestController
@RequestMapping(ApiPaths.CUSTOMER_AREA + "/orders")
@Tag(name = "Area cliente - Ordini")
class CustomerAreaOrderController {

    private final CustomerOrderService orders;

    CustomerAreaOrderController(CustomerOrderService orders) {
        this.orders = orders;
    }

    @GetMapping
    @Operation(summary = "Ordini del negozio online fatti dal cliente, dal piu' recente")
    List<AccountOrderResponse> mine(
            @RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session) {
        return orders.ofAccount(session);
    }
}
