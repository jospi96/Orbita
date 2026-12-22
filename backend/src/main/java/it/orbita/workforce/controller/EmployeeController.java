package it.orbita.workforce.controller;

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

import it.orbita.shared.web.ApiPaths;
import it.orbita.workforce.dto.AccountOption;
import it.orbita.workforce.dto.EmployeeRequest;
import it.orbita.workforce.dto.EmployeeResponse;
import it.orbita.workforce.service.EmployeeService;

/** Schede delle persone, senza dati economici. */
@RestController
@RequestMapping(ApiPaths.WORKFORCE + "/employees")
@Tag(name = "Personale")
@PreAuthorize("hasAuthority('PERSONNEL_MANAGE')")
class EmployeeController {

    private final EmployeeService service;

    EmployeeController(EmployeeService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Elenca le persone, anche non piu' attive")
    List<EmployeeResponse> list() {
        return service.list();
    }

    @GetMapping("/accounts")
    @Operation(summary = "Account dell'azienda da collegare a una persona")
    List<AccountOption> accounts() {
        return service.accounts();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge una persona")
    EmployeeResponse create(@Valid @RequestBody EmployeeRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica la scheda di una persona")
    EmployeeResponse update(@PathVariable UUID id, @Valid @RequestBody EmployeeRequest request) {
        return service.update(id, request);
    }
}
