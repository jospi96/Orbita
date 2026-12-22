package it.orbita.consulting.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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

import it.orbita.consulting.dto.OfferOutcomeRequest;
import it.orbita.consulting.dto.OfferRequest;
import it.orbita.consulting.dto.OfferResponse;
import it.orbita.consulting.service.OfferService;
import it.orbita.shared.web.ApiPaths;

/** Offerte ai clienti. */
@RestController
@RequestMapping(ApiPaths.CONSULTING + "/offers")
@Tag(name = "Consulenza - Offerte")
@PreAuthorize("hasAnyAuthority('CONSULTING_MANAGE', 'CONSULTING_LEAD')")
class OfferController {

    private final OfferService service;

    OfferController(OfferService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Elenca le offerte")
    List<OfferResponse> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Scrive un'offerta")
    OfferResponse create(@Valid @RequestBody OfferRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica un'offerta e la riporta in bozza")
    OfferResponse update(@PathVariable UUID id, @Valid @RequestBody OfferRequest request) {
        return service.update(id, request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Legge un'offerta")
    OfferResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping("/{id}/send")
    @Operation(summary = "Manda l'offerta al cliente per email")
    OfferResponse send(@PathVariable UUID id) {
        return service.send(id);
    }

    @PostMapping("/{id}/outcome")
    @Operation(summary = "Registra la risposta avuta fuori dal link")
    OfferResponse recordOutcome(@PathVariable UUID id, @Valid @RequestBody OfferOutcomeRequest request) {
        return service.recordOutcome(id, request);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Annulla l'offerta")
    OfferResponse cancel(@PathVariable UUID id) {
        return service.cancel(id);
    }

    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Scarica il PDF")
    ResponseEntity<byte[]> pdf(@PathVariable UUID id) {
        return OfferFiles.download(service.pdf(id));
    }
}
