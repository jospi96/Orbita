package it.orbita.workforce.controller;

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

import it.orbita.shared.web.ApiPaths;
import it.orbita.workforce.dto.AgreementRequest;
import it.orbita.workforce.dto.AgreementResponse;
import it.orbita.workforce.dto.AgreementTemplate;
import it.orbita.workforce.service.AgreementService;

/** Contratti nazionali con i minimi per livello. */
@RestController
@RequestMapping(ApiPaths.WORKFORCE + "/agreements")
@Tag(name = "Personale - Contratti nazionali")
@PreAuthorize("hasAuthority('SALARIES_MANAGE')")
class AgreementController {

    private final AgreementService service;

    AgreementController(AgreementService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Contratti nazionali dell'azienda")
    List<AgreementResponse> list() {
        return service.list();
    }

    @GetMapping("/templates")
    @Operation(summary = "Contratti nazionali gia' compilati da cui partire")
    List<AgreementTemplate> templates() {
        return service.templates();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un contratto nazionale")
    AgreementResponse create(@Valid @RequestBody AgreementRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica regole e minimi")
    AgreementResponse update(@PathVariable UUID id, @Valid @RequestBody AgreementRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un contratto nazionale non usato")
    void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
