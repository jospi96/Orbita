package it.orbita.ecommerce.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.ecommerce.dto.CheckoutQuote;
import it.orbita.ecommerce.dto.CheckoutQuoteRequest;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.PublicQuoteResponse;
import it.orbita.ecommerce.dto.QuoteAcceptRequest;
import it.orbita.ecommerce.dto.QuoteExtensionRequest;
import it.orbita.ecommerce.dto.QuoteOrderRequest;
import it.orbita.ecommerce.service.QuoteCheckoutService;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.shared.web.ApiPaths;

/** Il preventivo dal lato del cliente: chi ha il link segreto lo legge e lo compra. */
@RestController
@RequestMapping(ApiPaths.SHOP + "/quotes/{token}")
@Tag(name = "Vetrina pubblica - Preventivi")
class PublicQuoteController {

    private final QuoteCheckoutService quotes;

    PublicQuoteController(QuoteCheckoutService quotes) {
        this.quotes = quotes;
    }

    @GetMapping
    @Operation(summary = "Preventivo con le scelte per comprarlo")
    PublicQuoteResponse get(HttpServletRequest request, @PathVariable String token) {
        return quotes.get(TenantFilter.shopDomain(request), token);
    }

    @PostMapping("/accept")
    @Operation(summary = "Accetta il preventivo, da pagare in un secondo momento")
    PublicQuoteResponse accept(
            HttpServletRequest request, @PathVariable String token, @Valid @RequestBody QuoteAcceptRequest body) {
        return quotes.accept(TenantFilter.shopDomain(request), token, body);
    }

    @PostMapping("/extension")
    @Operation(summary = "Chiede all'azienda di prorogare la validita'")
    PublicQuoteResponse askExtension(
            HttpServletRequest request, @PathVariable String token, @Valid @RequestBody QuoteExtensionRequest body) {
        return quotes.askExtension(TenantFilter.shopDomain(request), token, body);
    }

    @PostMapping("/summary")
    @Operation(summary = "Totale e IVA per la consegna e il pagamento scelti")
    CheckoutQuote summary(
            HttpServletRequest request, @PathVariable String token, @Valid @RequestBody CheckoutQuoteRequest body) {
        return quotes.summary(TenantFilter.shopDomain(request), token, body);
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Compra il preventivo: crea l'ordine e avvia il pagamento")
    OrderResponse order(
            HttpServletRequest request,
            @PathVariable String token,
            @RequestHeader(name = ShopAccountController.HEADER, required = false) @Nullable String session,
            @Valid @RequestBody QuoteOrderRequest body) {
        return quotes.order(TenantFilter.shopDomain(request), token, body, session);
    }
}
