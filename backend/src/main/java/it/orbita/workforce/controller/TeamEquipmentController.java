package it.orbita.workforce.controller;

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

import it.orbita.shared.web.ApiPaths;
import it.orbita.workforce.dto.EquipmentDecisionRequest;
import it.orbita.workforce.dto.EquipmentRequestResponse;
import it.orbita.workforce.service.EquipmentRequestService;

/** Richieste di dotazioni del proprio gruppo, e quelle sopra il limite per l'amministratore. */
@RestController
@RequestMapping(ApiPaths.WORKFORCE + "/team-equipment-requests")
@Tag(name = "Personale - Approvazione delle dotazioni")
@PreAuthorize("hasAnyAuthority('TEAM_APPROVE', 'PERSONNEL_MANAGE', 'EQUIPMENT_AUTHORIZE')")
class TeamEquipmentController {

    private final EquipmentRequestService service;

    TeamEquipmentController(EquipmentRequestService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Richieste in attesa di risposta")
    List<EquipmentRequestResponse> toDecide() {
        return service.toDecide();
    }

    @PostMapping("/{id}/decision")
    @Operation(summary = "Approva o rifiuta una richiesta")
    EquipmentRequestResponse decide(@PathVariable UUID id, @Valid @RequestBody EquipmentDecisionRequest request) {
        return service.decide(id, request);
    }
}
