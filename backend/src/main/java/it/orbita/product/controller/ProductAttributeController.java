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

import it.orbita.product.dto.AttributeValueRequest;
import it.orbita.product.dto.AttributeValueResponse;
import it.orbita.product.dto.ProductAttributeRequest;
import it.orbita.product.dto.ProductAttributeResponse;
import it.orbita.product.service.ProductAttributeService;
import it.orbita.shared.web.ApiPaths;

/** Attributi personalizzati e loro valori (Admin/Manager con PRODUCTS_MANAGE). */
@RestController
@RequestMapping(ApiPaths.CATALOG + "/attributes")
@Tag(name = "Catalogo - Attributi")
@PreAuthorize("hasAuthority('PRODUCTS_MANAGE')")
class ProductAttributeController {

    private final ProductAttributeService attributes;

    ProductAttributeController(ProductAttributeService attributes) {
        this.attributes = attributes;
    }

    @GetMapping
    @Operation(summary = "Elenca gli attributi con i loro valori")
    List<ProductAttributeResponse> list() {
        return attributes.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un attributo")
    ProductAttributeResponse create(@Valid @RequestBody ProductAttributeRequest request) {
        return attributes.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica un attributo")
    ProductAttributeResponse update(@PathVariable UUID id, @Valid @RequestBody ProductAttributeRequest request) {
        return attributes.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cancella un attributo non usato")
    void delete(@PathVariable UUID id) {
        attributes.delete(id);
    }

    @PostMapping("/{id}/values")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un valore all'attributo")
    AttributeValueResponse addValue(@PathVariable UUID id, @Valid @RequestBody AttributeValueRequest request) {
        return attributes.addValue(id, request);
    }

    @PutMapping("/{id}/values/{valueId}")
    @Operation(summary = "Modifica un valore")
    AttributeValueResponse updateValue(
            @PathVariable UUID id, @PathVariable UUID valueId, @Valid @RequestBody AttributeValueRequest request) {
        return attributes.updateValue(id, valueId, request);
    }

    @DeleteMapping("/{id}/values/{valueId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cancella un valore non usato")
    void deleteValue(@PathVariable UUID id, @PathVariable UUID valueId) {
        attributes.deleteValue(id, valueId);
    }
}
