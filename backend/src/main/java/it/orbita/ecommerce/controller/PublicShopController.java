package it.orbita.ecommerce.controller;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.ecommerce.dto.CartContactRequest;
import it.orbita.ecommerce.dto.CartCreateRequest;
import it.orbita.ecommerce.dto.CartLineRequest;
import it.orbita.ecommerce.dto.CartPreferencesRequest;
import it.orbita.ecommerce.dto.CheckoutQuote;
import it.orbita.ecommerce.dto.CheckoutQuoteRequest;
import it.orbita.ecommerce.dto.CheckoutResponse;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.PlaceOrderRequest;
import it.orbita.ecommerce.dto.ReturnOptionsResponse;
import it.orbita.ecommerce.dto.ReturnRequest;
import it.orbita.ecommerce.dto.ShopCart;
import it.orbita.ecommerce.dto.ShopProduct;
import it.orbita.ecommerce.dto.ShopProductPage;
import it.orbita.ecommerce.dto.ShopQuery;
import it.orbita.ecommerce.dto.ShopStorefrontResponse;
import it.orbita.ecommerce.service.CheckoutService;
import it.orbita.ecommerce.service.CustomerOrderService;
import it.orbita.ecommerce.service.OnlinePaymentService;
import it.orbita.ecommerce.service.ShopCartService;
import it.orbita.ecommerce.service.ShopReturnService;
import it.orbita.ecommerce.service.ShopService;
import it.orbita.product.dto.PublicFilters;
import it.orbita.product.dto.PublicSearch.PublicSort;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.shared.web.ApiPaths;

/**
 * Negozio online aperto a tutti, senza account. L'insegna si riconosce dal dominio della richiesta
 * (o dall'header {@code X-Shop-Domain} quando il frontend sta dietro un proxy).
 */
@RestController
@RequestMapping(ApiPaths.SHOP)
@Tag(name = "Negozio online")
class PublicShopController {

    private final ShopService shop;
    private final ShopCartService carts;
    private final CheckoutService checkout;
    private final OnlinePaymentService payments;
    private final ShopReturnService returns;
    private final CustomerOrderService customerOrders;

    PublicShopController(
            ShopService shop,
            ShopCartService carts,
            CheckoutService checkout,
            OnlinePaymentService payments,
            ShopReturnService returns,
            CustomerOrderService customerOrders) {
        this.shop = shop;
        this.carts = carts;
        this.checkout = checkout;
        this.payments = payments;
        this.returns = returns;
        this.customerOrders = customerOrders;
    }

    @GetMapping("/storefront")
    @Operation(summary = "Dati del negozio: menu, categorie, footer, opinioni, lingue e valute")
    ShopStorefrontResponse storefront(
            HttpServletRequest request,
            @RequestParam(required = false) @Nullable String language,
            @RequestParam(required = false) @Nullable String currency) {
        return shop.storefront(TenantFilter.shopDomain(request), language, currency);
    }

    @GetMapping("/filters")
    @Operation(summary = "Marchi e attributi con cui filtrare i prodotti")
    PublicFilters filters() {
        return shop.filters();
    }

    @GetMapping("/products")
    @Operation(summary = "Cerca i prodotti pubblicati, con filtri, ordinamento e prezzi nella valuta scelta")
    ShopProductPage products(
            HttpServletRequest request,
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(required = false) @Nullable UUID category,
            @RequestParam(required = false) @Nullable UUID brand,
            @RequestParam(required = false, defaultValue = "") Set<UUID> values,
            @RequestParam(required = false) @Nullable BigDecimal minPrice,
            @RequestParam(required = false) @Nullable BigDecimal maxPrice,
            @RequestParam(defaultValue = "TITLE") PublicSort sort,
            @RequestParam(required = false) @Nullable String language,
            @RequestParam(required = false) @Nullable String currency,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size) {
        return shop.products(
                TenantFilter.shopDomain(request),
                new ShopQuery(q, category, brand, values, minPrice, maxPrice, sort, language, currency, page, size));
    }

    @GetMapping("/products/{code}")
    @Operation(summary = "Scheda prodotto con varianti, prezzi e disponibilita'")
    ShopProduct product(
            HttpServletRequest request,
            @PathVariable String code,
            @RequestParam(required = false) @Nullable String language,
            @RequestParam(required = false) @Nullable String currency) {
        return shop.product(TenantFilter.shopDomain(request), code, language, currency);
    }

    @PostMapping("/carts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un carrello; il token restituito lo ritrova per 60 giorni")
    ShopCart createCart(HttpServletRequest request, @Valid @RequestBody CartCreateRequest body) {
        return carts.create(TenantFilter.shopDomain(request), body);
    }

    @GetMapping("/carts/{token}")
    @Operation(summary = "Legge il carrello con i prezzi di oggi")
    ShopCart cart(HttpServletRequest request, @PathVariable String token) {
        return carts.get(TenantFilter.shopDomain(request), token);
    }

    @PutMapping("/carts/{token}")
    @Operation(summary = "Cambia lingua e valuta del carrello")
    ShopCart preferences(
            HttpServletRequest request, @PathVariable String token, @Valid @RequestBody CartPreferencesRequest body) {
        return carts.setPreferences(TenantFilter.shopDomain(request), token, body);
    }

    @PutMapping("/carts/{token}/contact")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "L'ospite accetta o toglie il promemoria del carrello via email")
    void setContact(
            HttpServletRequest request, @PathVariable String token, @Valid @RequestBody CartContactRequest body) {
        carts.setContact(TenantFilter.shopDomain(request), token, body, request.getRemoteAddr());
    }

    @PutMapping("/carts/{token}/lines/{variantId}")
    @Operation(summary = "Imposta la quantita' di una variante nel carrello (zero la toglie)")
    ShopCart setLine(
            HttpServletRequest request,
            @PathVariable String token,
            @PathVariable UUID variantId,
            @Valid @RequestBody CartLineRequest body) {
        return carts.setLine(TenantFilter.shopDomain(request), token, variantId, body.quantity());
    }

    @DeleteMapping("/carts/{token}/lines/{variantId}")
    @Operation(summary = "Toglie una variante dal carrello")
    ShopCart removeLine(HttpServletRequest request, @PathVariable String token, @PathVariable UUID variantId) {
        return carts.setLine(TenantFilter.shopDomain(request), token, variantId, 0);
    }

    @PostMapping("/carts/{token}/checkout")
    @Operation(summary = "Apre il checkout: prenota la merce per i minuti impostati e restituisce scadenza e opzioni")
    CheckoutResponse startCheckout(HttpServletRequest request, @PathVariable String token) {
        return checkout.start(TenantFilter.shopDomain(request), token);
    }

    @PostMapping("/carts/{token}/checkout/quote")
    @Operation(summary = "Calcola spedizione, supplementi, IVA e totale per le scelte fatte finora")
    CheckoutQuote quote(
            HttpServletRequest request, @PathVariable String token, @Valid @RequestBody CheckoutQuoteRequest body) {
        return checkout.quote(TenantFilter.shopDomain(request), token, body);
    }

    @PostMapping("/carts/{token}/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Conferma l'ordine, come ospite o con l'account, e svuota il carrello")
    OrderResponse placeOrder(
            HttpServletRequest request,
            @PathVariable String token,
            @RequestHeader(name = ShopAccountController.HEADER, required = false) @Nullable String session,
            @Valid @RequestBody PlaceOrderRequest body) {
        return checkout.place(TenantFilter.shopDomain(request), token, body, session);
    }

    @GetMapping("/orders/{token}")
    @Operation(summary = "Ordine letto con il link segreto dell'ospite")
    OrderResponse order(HttpServletRequest request, @PathVariable String token) {
        return checkout.order(TenantFilter.shopDomain(request), token);
    }

    @PostMapping("/orders/{token}/cancel")
    @Operation(summary = "Il cliente annulla un ordine non spedito, entro il tempo concesso dall'azienda")
    OrderResponse cancelOrder(HttpServletRequest request, @PathVariable String token) {
        return customerOrders.cancel(TenantFilter.shopDomain(request), token);
    }

    @GetMapping("/orders/{token}/returns")
    @Operation(summary = "Resi dell'ordine e articoli che si possono ancora rendere")
    ReturnOptionsResponse returns(HttpServletRequest request, @PathVariable String token) {
        return returns.options(TenantFilter.shopDomain(request), token);
    }

    @PostMapping("/orders/{token}/returns")
    @Operation(summary = "Chiede il reso di una parte o di tutto l'ordine")
    ReturnOptionsResponse requestReturn(
            HttpServletRequest request, @PathVariable String token, @Valid @RequestBody ReturnRequest body) {
        return returns.request(TenantFilter.shopDomain(request), token, body);
    }

    @PostMapping("/orders/{token}/payment/confirm")
    @Operation(summary = "Al ritorno dal pagamento online chiede l'esito al provider e aggiorna l'ordine")
    OrderResponse confirmPayment(HttpServletRequest request, @PathVariable String token) {
        return payments.confirm(TenantFilter.shopDomain(request), token);
    }

    @PostMapping("/payments/{method}/webhook")
    @Operation(summary = "Notifica del provider di pagamento (es. Stripe), verificata con la firma")
    void paymentWebhook(
            HttpServletRequest request, @PathVariable String method, @RequestBody(required = false) String body) {
        Map<String, String> headers = new HashMap<>();
        for (String name : Collections.list(request.getHeaderNames())) {
            headers.put(name.toLowerCase(Locale.ROOT), request.getHeader(name));
        }
        payments.webhook(TenantFilter.shopDomain(request), method, headers, body == null ? "" : body);
    }
}
