package it.orbita.workforce.controller;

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

import it.orbita.shared.web.ApiPaths;
import it.orbita.shared.web.FileResponses;
import it.orbita.workforce.dto.DecisionRequest;
import it.orbita.workforce.dto.ExpenseFile;
import it.orbita.workforce.dto.ExpenseReportResponse;
import it.orbita.workforce.dto.ExpenseSettingsDto;
import it.orbita.workforce.dto.ReimburseRequest;
import it.orbita.workforce.service.ExpenseService;

/** Approvazione, rimborso e regole delle note spese. */
@RestController
@RequestMapping(ApiPaths.WORKFORCE)
@Tag(name = "Personale - Note spese")
class ExpenseController {

    private static final String APPROVER = "hasAnyAuthority('TEAM_APPROVE', 'PERSONNEL_MANAGE')";
    private static final String MANAGER = "hasAuthority('EXPENSES_MANAGE')";

    private final ExpenseService service;

    ExpenseController(ExpenseService service) {
        this.service = service;
    }

    @GetMapping("/team-expenses")
    @PreAuthorize(APPROVER)
    @Operation(summary = "Note spese in attesa di risposta")
    List<ExpenseReportResponse> toDecide() {
        return service.toDecide();
    }

    @PostMapping("/team-expenses/{id}/decision")
    @PreAuthorize(APPROVER)
    @Operation(summary = "Approva una nota spese o la rimanda indietro")
    ExpenseReportResponse decide(@PathVariable UUID id, @Valid @RequestBody DecisionRequest request) {
        return service.decide(id, request);
    }

    @GetMapping("/expenses/{id}/items/{itemId}/receipt")
    @PreAuthorize("hasAnyAuthority('EXPENSES_OWN', 'TEAM_APPROVE', 'PERSONNEL_MANAGE', 'EXPENSES_MANAGE')")
    @Operation(summary = "Ricevuta di una spesa")
    ResponseEntity<byte[]> receipt(@PathVariable UUID id, @PathVariable UUID itemId) {
        ExpenseFile file = service.receipt(id, itemId);
        return FileResponses.attachment(file.name(), MediaType.parseMediaType(file.mediaType()), file.content());
    }

    @GetMapping("/expenses")
    @PreAuthorize(MANAGER)
    @Operation(summary = "Note spese da rimborsare e rimborsate nell'ultimo anno")
    List<ExpenseReportResponse> payable() {
        return service.payable();
    }

    @PostMapping("/expenses/reimburse")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(MANAGER)
    @Operation(summary = "Segna delle note spese come rimborsate")
    void reimburse(@Valid @RequestBody ReimburseRequest request) {
        service.reimburse(request);
    }

    @GetMapping("/expenses/settings")
    @PreAuthorize(MANAGER)
    @Operation(summary = "Regole di trasferte e note spese")
    ExpenseSettingsDto settings() {
        return service.settings();
    }

    @PutMapping("/expenses/settings")
    @PreAuthorize(MANAGER)
    @Operation(summary = "Cambia le regole di trasferte e note spese")
    ExpenseSettingsDto updateSettings(@Valid @RequestBody ExpenseSettingsDto request) {
        return service.updateSettings(request);
    }
}
