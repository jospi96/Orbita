package it.orbita.product.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.product.dto.ProductImageRequest;
import it.orbita.product.dto.ProductImageResponse;
import it.orbita.product.service.CatalogShopSettingsService;
import it.orbita.product.service.ProductImageService;
import it.orbita.shared.web.ApiPaths;

/** Foto, prezzi in valuta e nomi delle categorie per lingua (Admin/Manager con PRODUCTS_MANAGE). */
@RestController
@RequestMapping(ApiPaths.CATALOG)
@Tag(name = "Catalogo - Vetrina")
@PreAuthorize("hasAuthority('PRODUCTS_MANAGE')")
class ProductShopController {

    private final ProductImageService images;
    private final CatalogShopSettingsService shopSettings;

    ProductShopController(ProductImageService images, CatalogShopSettingsService shopSettings) {
        this.images = images;
        this.shopSettings = shopSettings;
    }

    @GetMapping("/products/{productId}/images")
    @Operation(summary = "Foto del prodotto")
    List<ProductImageResponse> images(@PathVariable UUID productId) {
        return images.list(productId);
    }

    @PostMapping(path = "/products/{productId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Carica una foto (PNG, JPEG, WebP), anche per una sola variante")
    ProductImageResponse addImage(
            @PathVariable UUID productId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) @Nullable UUID variantId)
            throws IOException {
        return images.add(productId, variantId, file.getOriginalFilename(), file.getBytes());
    }

    @PutMapping("/products/{productId}/images/{imageId}")
    @Operation(summary = "Cambia posizione, variante e testo alternativo di una foto")
    ProductImageResponse updateImage(
            @PathVariable UUID productId, @PathVariable UUID imageId, @Valid @RequestBody ProductImageRequest request) {
        return images.update(productId, imageId, request);
    }

    @DeleteMapping("/products/{productId}/images/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Toglie una foto dal prodotto")
    void deleteImage(@PathVariable UUID productId, @PathVariable UUID imageId) {
        images.delete(productId, imageId);
    }

    @GetMapping("/variants/{variantId}/prices")
    @Operation(summary = "Prezzi fissati a mano per valuta")
    Map<String, BigDecimal> prices(@PathVariable UUID variantId) {
        return shopSettings.fixedPrices(variantId);
    }

    @PutMapping("/variants/{variantId}/prices")
    @Operation(summary = "Sostituisce i prezzi fissi per valuta (es. {\"USD\": 29.90})")
    Map<String, BigDecimal> replacePrices(@PathVariable UUID variantId, @RequestBody Map<String, BigDecimal> prices) {
        return shopSettings.replaceFixedPrices(variantId, prices);
    }

    @GetMapping("/categories/{categoryId}/names")
    @Operation(summary = "Nomi della categoria per lingua")
    Map<String, String> categoryNames(@PathVariable UUID categoryId) {
        return shopSettings.categoryNames(categoryId);
    }

    @PutMapping("/categories/{categoryId}/names")
    @Operation(summary = "Sostituisce i nomi della categoria per lingua")
    Map<String, String> replaceCategoryNames(@PathVariable UUID categoryId, @RequestBody Map<String, String> names) {
        return shopSettings.replaceCategoryNames(categoryId, names);
    }
}
