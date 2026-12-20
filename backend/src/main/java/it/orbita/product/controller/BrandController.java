package it.orbita.product.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.product.dto.BrandRequest;
import it.orbita.product.dto.BrandResponse;
import it.orbita.product.service.BrandService;
import it.orbita.shared.web.ApiPaths;

/** Marchi dei produttori (Admin/Manager con PRODUCTS_MANAGE). */
@RestController
@RequestMapping(ApiPaths.CATALOG + "/brands")
@Tag(name = "Catalogo - Marchi")
@PreAuthorize("hasAuthority('PRODUCTS_MANAGE')")
class BrandController {

    private final BrandService brands;

    BrandController(BrandService brands) {
        this.brands = brands;
    }

    @GetMapping
    @Operation(summary = "Elenca i marchi")
    List<BrandResponse> list() {
        return brands.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un marchio")
    BrandResponse create(@Valid @RequestBody BrandRequest request) {
        return brands.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Rinomina un marchio")
    BrandResponse update(@PathVariable UUID id, @Valid @RequestBody BrandRequest request) {
        return brands.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cancella un marchio non usato")
    void delete(@PathVariable UUID id) {
        brands.delete(id);
    }
}
