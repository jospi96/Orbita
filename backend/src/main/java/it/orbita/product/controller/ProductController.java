package it.orbita.product.controller;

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

import it.orbita.product.dto.GenerateVariantsRequest;
import it.orbita.product.dto.NewVariantRequest;
import it.orbita.product.dto.ProductPageResponse;
import it.orbita.product.dto.ProductRequest;
import it.orbita.product.dto.ProductResponse;
import it.orbita.product.dto.ProductStatusRequest;
import it.orbita.product.dto.VariantRequest;
import it.orbita.product.dto.VariantResponse;
import it.orbita.product.model.ProductStatus;
import it.orbita.product.service.ProductService;
import it.orbita.shared.web.ApiPaths;

/** Prodotti e varianti (Admin/Manager con PRODUCTS_MANAGE). */
@RestController
@RequestMapping(ApiPaths.CATALOG + "/products")
@Tag(name = "Catalogo - Prodotti")
@PreAuthorize("hasAuthority('PRODUCTS_MANAGE')")
class ProductController {

    private final ProductService products;

    ProductController(ProductService products) {
        this.products = products;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('PRODUCTS_MANAGE', 'STOREFRONT_MANAGE', 'DISCOUNTS_MANAGE')")
    @Operation(summary = "Cerca i prodotti per codice o titolo")
    ProductPageResponse search(
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(required = false) @Nullable ProductStatus status,
            @RequestParam(required = false) @Nullable UUID categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return products.search(q, status, categoryId, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Scheda del prodotto con traduzioni e varianti")
    ProductResponse get(@PathVariable UUID id) {
        return products.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un prodotto")
    ProductResponse create(@Valid @RequestBody ProductRequest request) {
        return products.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica un prodotto")
    ProductResponse update(@PathVariable UUID id, @Valid @RequestBody ProductRequest request) {
        return products.update(id, request);
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "Pubblica il prodotto o lo rimette in bozza")
    ProductResponse changeStatus(@PathVariable UUID id, @Valid @RequestBody ProductStatusRequest request) {
        return products.changeStatus(id, request);
    }

    @PostMapping("/{id}/variants/generate")
    @Operation(summary = "Genera le varianti dalle combinazioni dei valori")
    ProductResponse generateVariants(@PathVariable UUID id, @Valid @RequestBody GenerateVariantsRequest request) {
        return products.generateVariants(id, request);
    }

    @PostMapping("/{id}/variants")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge una variante")
    VariantResponse addVariant(@PathVariable UUID id, @Valid @RequestBody NewVariantRequest request) {
        return products.addVariant(id, request);
    }

    @PutMapping("/{id}/variants/{variantId}")
    @Operation(summary = "Modifica o disattiva una variante")
    VariantResponse updateVariant(
            @PathVariable UUID id, @PathVariable UUID variantId, @Valid @RequestBody VariantRequest request) {
        return products.updateVariant(id, variantId, request);
    }
}
