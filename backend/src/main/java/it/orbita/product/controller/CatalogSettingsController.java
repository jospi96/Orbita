package it.orbita.product.controller;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.product.dto.CatalogSettingsRequest;
import it.orbita.product.dto.CatalogSettingsResponse;
import it.orbita.product.service.CatalogSettingsService;
import it.orbita.shared.web.ApiPaths;

/** Lingue del catalogo (Admin/Manager con PRODUCTS_MANAGE). */
@RestController
@RequestMapping(ApiPaths.CATALOG + "/settings")
@Tag(name = "Catalogo - Lingue")
@PreAuthorize("hasAuthority('PRODUCTS_MANAGE')")
class CatalogSettingsController {

    private final CatalogSettingsService settings;

    CatalogSettingsController(CatalogSettingsService settings) {
        this.settings = settings;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('PRODUCTS_MANAGE', 'STOREFRONT_MANAGE')")
    @Operation(summary = "Lingue del catalogo")
    CatalogSettingsResponse get() {
        return settings.get();
    }

    @PutMapping
    @Operation(summary = "Imposta la lingua predefinita e le lingue attive")
    CatalogSettingsResponse update(@Valid @RequestBody CatalogSettingsRequest request) {
        return settings.update(request);
    }
}
