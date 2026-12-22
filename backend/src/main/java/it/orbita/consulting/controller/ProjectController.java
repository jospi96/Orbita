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

import it.orbita.consulting.dto.ProjectRequest;
import it.orbita.consulting.dto.ProjectResponse;
import it.orbita.consulting.service.ProjectService;
import it.orbita.shared.web.ApiPaths;

/** Commesse con consulenti, tariffe e budget. */
@RestController
@RequestMapping(ApiPaths.CONSULTING + "/projects")
@Tag(name = "Consulenza - Commesse")
@PreAuthorize("hasAnyAuthority('CONSULTING_MANAGE', 'CONSULTING_LEAD')")
class ProjectController {

    private final ProjectService service;

    ProjectController(ProjectService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Elenca le commesse")
    List<ProjectResponse> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea una commessa senza offerta")
    ProjectResponse create(@Valid @RequestBody ProjectRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica una commessa")
    ProjectResponse update(@PathVariable UUID id, @Valid @RequestBody ProjectRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "Chiude la commessa")
    ProjectResponse close(@PathVariable UUID id) {
        return service.close(id);
    }

    @PostMapping("/{id}/reopen")
    @Operation(summary = "Riapre la commessa")
    ProjectResponse reopen(@PathVariable UUID id) {
        return service.reopen(id);
    }
}
