package it.orbita.workforce.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.shared.web.ApiPaths;
import it.orbita.workforce.dto.AbsenceRequest;
import it.orbita.workforce.dto.AbsenceResponse;
import it.orbita.workforce.dto.LeaveArea;
import it.orbita.workforce.service.AbsenceService;

/** Ferie e permessi di chi ha fatto l'accesso: mai quelli di altri. */
@RestController
@RequestMapping(ApiPaths.WORKFORCE + "/my-absences")
@Tag(name = "Personale - Area personale")
@PreAuthorize("hasAuthority('ABSENCES_OWN')")
class MyAbsenceController {

    private final AbsenceService service;

    MyAbsenceController(AbsenceService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "I miei saldi e le mie assenze")
    LeaveArea mine() {
        return service.mine();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Chiede ferie o permessi, o comunica una malattia")
    AbsenceResponse request(@Valid @RequestBody AbsenceRequest request) {
        return service.request(request);
    }

    @PostMapping("/{id}/withdraw")
    @Operation(summary = "Ritira una mia assenza")
    AbsenceResponse withdraw(@PathVariable UUID id) {
        return service.withdraw(id);
    }
}
