package it.orbita.consulting.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.consulting.dto.TimesheetResponse;
import it.orbita.consulting.dto.TimesheetSummary;
import it.orbita.consulting.service.TimesheetService;
import it.orbita.shared.web.ApiPaths;
import it.orbita.workforce.dto.DecisionRequest;

/** Ore del proprio gruppo, o di tutti per chi gestisce il personale. */
@RestController
@RequestMapping(ApiPaths.CONSULTING + "/team-timesheets")
@Tag(name = "Consulenza - Approvazione ore")
@PreAuthorize("hasAnyAuthority('TEAM_APPROVE', 'PERSONNEL_MANAGE')")
class TeamTimesheetController {

    private final TimesheetService service;

    TeamTimesheetController(TimesheetService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Mesi in attesa e approvati nell'ultimo anno")
    List<TimesheetSummary> team() {
        return service.team();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ore di una persona in un mese")
    TimesheetResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping("/{id}/decision")
    @Operation(summary = "Approva le ore o le rimanda indietro")
    TimesheetResponse decide(@PathVariable UUID id, @Valid @RequestBody DecisionRequest request) {
        return service.decide(id, request);
    }
}
