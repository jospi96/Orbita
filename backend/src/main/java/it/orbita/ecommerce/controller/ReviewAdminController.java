package it.orbita.ecommerce.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.ecommerce.dto.ReviewPageResponse;
import it.orbita.ecommerce.dto.ReviewResponse;
import it.orbita.ecommerce.dto.ReviewSettingsDto;
import it.orbita.ecommerce.dto.ReviewUpdateRequest;
import it.orbita.ecommerce.model.ReviewStatus;
import it.orbita.ecommerce.service.ReviewService;
import it.orbita.shared.web.ApiPaths;

/** Recensioni dei prodotti nel gestionale. */
@RestController
@RequestMapping(ApiPaths.SHOP_ADMIN + "/reviews")
@Tag(name = "Negozio online - Recensioni")
@PreAuthorize("hasAuthority('STOREFRONT_MANAGE')")
class ReviewAdminController {

    private final ReviewService reviews;

    ReviewAdminController(ReviewService reviews) {
        this.reviews = reviews;
    }

    @GetMapping
    @Operation(summary = "Recensioni dalla piu' recente, filtrabili per stato")
    ReviewPageResponse list(
            @RequestParam(required = false) @Nullable ReviewStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return reviews.search(status, page, size);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Pubblica, rifiuta o mette in home una recensione e risponde al cliente")
    ReviewResponse update(@PathVariable UUID id, @Valid @RequestBody ReviewUpdateRequest request) {
        return reviews.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina una recensione")
    void delete(@PathVariable UUID id) {
        reviews.delete(id);
    }

    @GetMapping("/settings")
    @Operation(summary = "Regole delle recensioni")
    ReviewSettingsDto settings() {
        return reviews.settings();
    }

    @PutMapping("/settings")
    @Operation(summary = "Attiva le recensioni, la moderazione e gli inviti a recensire")
    ReviewSettingsDto updateSettings(@Valid @RequestBody ReviewSettingsDto request) {
        return reviews.updateSettings(request);
    }
}
