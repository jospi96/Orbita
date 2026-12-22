package it.orbita.ecommerce.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.ecommerce.dto.OrderReviewsResponse;
import it.orbita.ecommerce.dto.ReviewSubmitRequest;
import it.orbita.ecommerce.dto.ShopReviewPage;
import it.orbita.ecommerce.service.ReviewService;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.shared.web.ApiPaths;

/** Recensioni nel negozio: si leggono dalla scheda prodotto e si scrivono dalla pagina dell'ordine. */
@RestController
@RequestMapping(ApiPaths.SHOP)
@Tag(name = "Negozio online - Recensioni dei clienti")
class PublicReviewController {

    private final ReviewService reviews;

    PublicReviewController(ReviewService reviews) {
        this.reviews = reviews;
    }

    @GetMapping("/products/{code}/reviews")
    @Operation(summary = "Recensioni pubblicate di un prodotto")
    ShopReviewPage ofProduct(
            @PathVariable String code,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return reviews.published(code, page, size);
    }

    @GetMapping("/orders/{token}/reviews")
    @Operation(summary = "Prodotti dell'ordine da recensire e recensioni gia' scritte")
    OrderReviewsResponse ofOrder(HttpServletRequest request, @PathVariable String token) {
        return reviews.ofOrder(TenantFilter.shopDomain(request), token);
    }

    @PostMapping("/orders/{token}/reviews")
    @Operation(summary = "Recensisce un prodotto dell'ordine")
    OrderReviewsResponse submit(
            HttpServletRequest request, @PathVariable String token, @Valid @RequestBody ReviewSubmitRequest body) {
        return reviews.submit(TenantFilter.shopDomain(request), token, body);
    }
}
