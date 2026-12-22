package it.orbita.payroll.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.payroll.dto.PayEntryRequest;
import it.orbita.payroll.dto.PayProfileDto;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.dto.SlipSummary;
import it.orbita.payroll.model.SlipKind;
import it.orbita.payroll.service.PayslipService;
import it.orbita.shared.web.ApiPaths;
import it.orbita.shared.web.FileResponses;

/** Cedolini del mese e dati fiscali delle persone. */
@RestController
@RequestMapping(ApiPaths.PAYROLL)
@Tag(name = "Cedolini")
@PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
class PayslipController {

    private final PayslipService service;

    PayslipController(PayslipService service) {
        this.service = service;
    }

    @GetMapping("/months/{month}")
    @Operation(summary = "Cedolini di tutti i dipendenti in un mese")
    List<SlipSummary> month(@PathVariable LocalDate month) {
        return service.month(month);
    }

    @GetMapping("/months/{month}/slips/{employeeId}")
    @Operation(summary = "Cedolino di una persona")
    SlipResponse slip(
            @PathVariable LocalDate month,
            @PathVariable UUID employeeId,
            @RequestParam(defaultValue = "ORDINARY") SlipKind kind) {
        return service.slip(month, employeeId, kind);
    }

    @GetMapping(value = "/months/{month}/slips/{employeeId}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Cedolino di una persona in PDF")
    ResponseEntity<byte[]> pdf(
            @PathVariable LocalDate month,
            @PathVariable UUID employeeId,
            @RequestParam(defaultValue = "ORDINARY") SlipKind kind) {
        return FileResponses.attachment(service.pdf(month, employeeId, kind));
    }

    @PostMapping("/months/{month}/slips/{employeeId}/entries")
    @Operation(summary = "Aggiunge una voce al cedolino")
    SlipResponse addEntry(
            @PathVariable LocalDate month, @PathVariable UUID employeeId, @Valid @RequestBody PayEntryRequest request) {
        return service.addEntry(month, employeeId, request);
    }

    @DeleteMapping("/months/{month}/slips/{employeeId}/entries/{entryId}")
    @Operation(summary = "Toglie una voce dal cedolino")
    SlipResponse deleteEntry(@PathVariable LocalDate month, @PathVariable UUID employeeId, @PathVariable UUID entryId) {
        return service.deleteEntry(month, employeeId, entryId);
    }

    @GetMapping("/profiles/{employeeId}/{year}")
    @Operation(summary = "Dati fiscali di una persona per un anno")
    PayProfileDto profile(@PathVariable UUID employeeId, @PathVariable int year) {
        return service.profile(employeeId, year);
    }

    @PutMapping("/profiles/{employeeId}/{year}")
    @Operation(summary = "Cambia i dati fiscali di una persona")
    PayProfileDto updateProfile(
            @PathVariable UUID employeeId, @PathVariable int year, @Valid @RequestBody PayProfileDto request) {
        return service.updateProfile(employeeId, year, request);
    }
}
