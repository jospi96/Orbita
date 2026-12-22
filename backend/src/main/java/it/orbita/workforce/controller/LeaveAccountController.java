package it.orbita.workforce.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.shared.web.ApiPaths;
import it.orbita.workforce.dto.LeaveAccountRequest;
import it.orbita.workforce.dto.LeaveAccountResponse;
import it.orbita.workforce.dto.WorkCalendarDto;
import it.orbita.workforce.service.AbsenceService;

/** Saldi di ferie e permessi e giorni di lavoro dell'azienda. */
@RestController
@RequestMapping(ApiPaths.WORKFORCE)
@Tag(name = "Personale - Ferie e calendario")
@PreAuthorize("hasAuthority('PERSONNEL_MANAGE')")
class LeaveAccountController {

    private final AbsenceService service;

    LeaveAccountController(AbsenceService service) {
        this.service = service;
    }

    @GetMapping("/leave-accounts")
    @Operation(summary = "Saldi delle persone attive")
    List<LeaveAccountResponse> accounts() {
        return service.accounts();
    }

    @PutMapping("/leave-accounts/{employeeId}")
    @Operation(summary = "Corregge la partenza del saldo di una persona")
    LeaveAccountResponse updateAccount(@PathVariable UUID employeeId, @Valid @RequestBody LeaveAccountRequest request) {
        return service.updateAccount(employeeId, request);
    }

    @GetMapping("/calendar")
    @Operation(summary = "Giorni di lavoro e chiusure aziendali")
    WorkCalendarDto workCalendar() {
        return service.workCalendar();
    }

    @PutMapping("/calendar")
    @Operation(summary = "Modifica giorni di lavoro e chiusure aziendali")
    WorkCalendarDto updateWorkCalendar(@Valid @RequestBody WorkCalendarDto request) {
        return service.updateWorkCalendar(request);
    }
}
