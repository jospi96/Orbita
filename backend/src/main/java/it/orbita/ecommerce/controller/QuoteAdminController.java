package it.orbita.ecommerce.controller;

import java.util.List;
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

import it.orbita.ecommerce.dto.QuoteArticle;
import it.orbita.ecommerce.dto.QuotePageResponse;
import it.orbita.ecommerce.dto.QuoteRequest;
import it.orbita.ecommerce.dto.QuoteResponse;
import it.orbita.ecommerce.dto.QuoteSettingsDto;
import it.orbita.ecommerce.model.QuoteStatus;
import it.orbita.ecommerce.service.QuoteService;
import it.orbita.shared.web.ApiPaths;

/** Preventivi nel back office (Admin/Manager con STOREFRONT_MANAGE). */
@RestController
@RequestMapping(ApiPaths.SHOP_ADMIN + "/quotes")
@Tag(name = "Negozio online - Preventivi")
@PreAuthorize("hasAuthority('STOREFRONT_MANAGE')")
class QuoteAdminController {

    private final QuoteService quotes;

    QuoteAdminController(QuoteService quotes) {
        this.quotes = quotes;
    }

    @GetMapping
    @Operation(summary = "Preventivi, prima quelli con una proroga da valutare; filtri per stato e testo")
    QuotePageResponse list(
            @RequestParam(required = false) @Nullable QuoteStatus status,
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return quotes.search(status, q, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Dettaglio di un preventivo")
    QuoteResponse get(@PathVariable UUID id) {
        return quotes.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un preventivo in bozza")
    QuoteResponse create(@Valid @RequestBody QuoteRequest request) {
        return quotes.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica un preventivo e lo riporta in bozza, da rimandare al cliente")
    QuoteResponse update(@PathVariable UUID id, @Valid @RequestBody QuoteRequest request) {
        return quotes.update(id, request);
    }

    @PostMapping("/{id}/send")
    @Operation(summary = "Manda al cliente l'email con il link di acquisto")
    QuoteResponse send(@PathVariable UUID id) {
        return quotes.send(id);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Annulla un preventivo: il link non vale piu'")
    QuoteResponse cancel(@PathVariable UUID id) {
        return quotes.cancel(id);
    }

    @GetMapping("/articles")
    @Operation(summary = "Articoli del catalogo da mettere in un preventivo, anche non pubblicati")
    List<QuoteArticle> articles(
            @RequestParam(required = false) @Nullable String q, @RequestParam(defaultValue = "EUR") String currency) {
        return quotes.articles(q, currency);
    }

    @GetMapping("/settings")
    @Operation(summary = "Valori proposti per i preventivi nuovi")
    QuoteSettingsDto settings() {
        return quotes.settings();
    }

    @PutMapping("/settings")
    @Operation(summary = "Cambia i valori proposti per i preventivi nuovi")
    QuoteSettingsDto updateSettings(@Valid @RequestBody QuoteSettingsDto request) {
        return quotes.updateSettings(request);
    }
}
