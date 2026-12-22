package it.orbita.workforce.controller;

import java.util.List;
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
import it.orbita.workforce.dto.DecisionRequest;
import it.orbita.workforce.service.AbsenceService;

/** Assenze del proprio gruppo, o di tutti per chi gestisce il personale. */
@RestController
@RequestMapping(ApiPaths.WORKFORCE + "/team-absences")
@Tag(name = "Personale - Approvazioni")
@PreAuthorize("hasAnyAuthority('TEAM_APPROVE', 'PERSONNEL_MANAGE')")
class TeamAbsenceController {

    private final AbsenceService service;

    TeamAbsenceController(AbsenceService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Assenze in attesa, in corso, future e recenti")
    List<AbsenceResponse> team() {
        return service.team();
    }

    @PostMapping("/{id}/decision")
    @Operation(summary = "Approva o rifiuta una richiesta")
    AbsenceResponse decide(@PathVariable UUID id, @Valid @RequestBody DecisionRequest request) {
        return service.decide(id, request);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Annulla un'assenza, anche gia' approvata")
    AbsenceResponse cancel(@PathVariable UUID id) {
        return service.cancel(id);
    }

    @PostMapping("/employees/{employeeId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra un'assenza per conto di una persona")
    AbsenceResponse register(@PathVariable UUID employeeId, @Valid @RequestBody AbsenceRequest request) {
        return service.register(employeeId, request);
    }
}
