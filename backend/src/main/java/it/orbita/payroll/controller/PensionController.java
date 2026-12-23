package it.orbita.payroll.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.payroll.dto.PensionFundRequest;
import it.orbita.payroll.dto.PensionFundResponse;
import it.orbita.payroll.dto.PensionReportResponse;
import it.orbita.payroll.service.PensionService;
import it.orbita.shared.table.TableFormat;
import it.orbita.shared.web.ApiPaths;
import it.orbita.shared.web.FileResponses;

/** Fondi pensione e distinte dei versamenti. */
@RestController
@RequestMapping(ApiPaths.PAYROLL + "/pension")
@Tag(name = "Fondi pensione")
@PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
class PensionController {

    private final PensionService service;

    PensionController(PensionService service) {
        this.service = service;
    }

    @GetMapping("/funds")
    @Operation(summary = "Fondi pensione dell'azienda")
    List<PensionFundResponse> funds() {
        return service.funds();
    }

    @GetMapping("/fund-templates")
    @Operation(summary = "Fondi di categoria gia' compilati")
    List<PensionFundRequest> templates() {
        return service.templates();
    }

    @PostMapping("/funds")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un fondo")
    PensionFundResponse create(@Valid @RequestBody PensionFundRequest request) {
        return service.create(request);
    }

    @PutMapping("/funds/{id}")
    @Operation(summary = "Modifica un fondo; le percentuali di chi e' gia' iscritto non cambiano")
    PensionFundResponse update(@PathVariable UUID id, @Valid @RequestBody PensionFundRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/funds/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un fondo senza iscritti")
    void delete(@PathVariable UUID id) {
        service.delete(id);
    }

    @GetMapping("/reports")
    @Operation(summary = "Distinte di un anno, dai mesi chiusi")
    List<PensionReportResponse> reports(@RequestParam int year) {
        return service.reports(year);
    }

    @GetMapping(value = "/reports/{fundId}/{from}/file", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @Operation(summary = "Distinta in CSV o Excel")
    ResponseEntity<byte[]> export(
            @PathVariable UUID fundId, @PathVariable LocalDate from, @RequestParam TableFormat format) {
        return FileResponses.attachment(service.export(fundId, from, format));
    }

    @PostMapping("/reports/{fundId}/{from}/sent")
    @Operation(summary = "Segna la distinta come mandata al fondo")
    PensionReportResponse markSent(@PathVariable UUID fundId, @PathVariable LocalDate from) {
        return service.markSent(fundId, from);
    }

    @DeleteMapping("/reports/{fundId}/{from}/sent")
    @Operation(summary = "Toglie il segno di distinta inviata")
    PensionReportResponse undoSent(@PathVariable UUID fundId, @PathVariable LocalDate from) {
        return service.undoSent(fundId, from);
    }
}
