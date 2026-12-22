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
import it.orbita.workforce.dto.ContractRequest;
import it.orbita.workforce.dto.CostSettingsDto;
import it.orbita.workforce.dto.PayAlertResponse;
import it.orbita.workforce.dto.PaySheetResponse;
import it.orbita.workforce.service.PayService;

/** Stipendi e costo del lavoro: solo per chi ha il permesso apposito. */
@RestController
@RequestMapping(ApiPaths.WORKFORCE)
@Tag(name = "Personale - Stipendi")
@PreAuthorize("hasAuthority('SALARIES_MANAGE')")
class PayController {

    private final PayService service;

    PayController(PayService service) {
        this.service = service;
    }

    @GetMapping("/employees/{employeeId}/pay")
    @Operation(summary = "Contratti di una persona e costo di oggi")
    PaySheetResponse sheet(@PathVariable UUID employeeId) {
        return service.sheet(employeeId);
    }

    @PostMapping("/employees/{employeeId}/pay/contracts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un contratto e chiude quello in corso")
    PaySheetResponse addContract(@PathVariable UUID employeeId, @Valid @RequestBody ContractRequest request) {
        return service.addContract(employeeId, request);
    }

    @PutMapping("/employees/{employeeId}/pay/contracts/{contractId}")
    @Operation(summary = "Corregge un contratto")
    PaySheetResponse updateContract(
            @PathVariable UUID employeeId, @PathVariable UUID contractId, @Valid @RequestBody ContractRequest request) {
        return service.updateContract(employeeId, contractId, request);
    }

    @DeleteMapping("/employees/{employeeId}/pay/contracts/{contractId}")
    @Operation(summary = "Elimina un contratto inserito per errore")
    PaySheetResponse deleteContract(@PathVariable UUID employeeId, @PathVariable UUID contractId) {
        return service.deleteContract(employeeId, contractId);
    }

    @GetMapping("/pay/alerts")
    @Operation(summary = "Persone sotto il minimo, oggi o al prossimo aumento")
    List<PayAlertResponse> alerts() {
        return service.alerts();
    }

    @GetMapping("/pay/settings")
    @Operation(summary = "Parametri del costo del lavoro")
    CostSettingsDto settings() {
        return service.settings();
    }

    @PutMapping("/pay/settings")
    @Operation(summary = "Cambia i parametri del costo del lavoro")
    CostSettingsDto updateSettings(@Valid @RequestBody CostSettingsDto request) {
        return service.updateSettings(request);
    }
}
