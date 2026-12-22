package it.orbita.consulting.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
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

import it.orbita.consulting.dto.ClientRequest;
import it.orbita.consulting.dto.ClientResponse;
import it.orbita.consulting.service.ClientCompanyService;
import it.orbita.shared.web.ApiPaths;

/** Aziende clienti e referenti. */
@RestController
@RequestMapping(ApiPaths.CONSULTING + "/clients")
@Tag(name = "Consulenza - Clienti")
@PreAuthorize("hasAnyAuthority('CONSULTING_MANAGE', 'CONSULTING_LEAD')")
class ClientCompanyController {

    private final ClientCompanyService service;

    ClientCompanyController(ClientCompanyService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Elenca le aziende clienti, anche non piu' attive")
    List<ClientResponse> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un'azienda cliente")
    ClientResponse create(@Valid @RequestBody ClientRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica un'azienda cliente")
    ClientResponse update(@PathVariable UUID id, @Valid @RequestBody ClientRequest request) {
        return service.update(id, request);
    }
}
