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

import it.orbita.product.dto.ProductCategoryRequest;
import it.orbita.product.dto.ProductCategoryResponse;
import it.orbita.product.service.ProductCategoryService;
import it.orbita.shared.web.ApiPaths;

/** Categorie e sottocategorie del catalogo (Admin/Manager con PRODUCTS_MANAGE). */
@RestController
@RequestMapping(ApiPaths.CATALOG + "/categories")
@Tag(name = "Catalogo - Categorie")
@PreAuthorize("hasAuthority('PRODUCTS_MANAGE')")
class ProductCategoryController {

    private final ProductCategoryService categories;

    ProductCategoryController(ProductCategoryService categories) {
        this.categories = categories;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('PRODUCTS_MANAGE', 'STOREFRONT_MANAGE', 'DISCOUNTS_MANAGE')")
    @Operation(summary = "Elenca le categorie con il loro percorso")
    List<ProductCategoryResponse> list() {
        return categories.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea una categoria o sottocategoria")
    ProductCategoryResponse create(@Valid @RequestBody ProductCategoryRequest request) {
        return categories.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica o sposta una categoria")
    ProductCategoryResponse update(@PathVariable UUID id, @Valid @RequestBody ProductCategoryRequest request) {
        return categories.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cancella una categoria senza sottocategorie")
    void delete(@PathVariable UUID id) {
        categories.delete(id);
    }
}
