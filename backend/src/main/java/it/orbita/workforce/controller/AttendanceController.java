package it.orbita.workforce.controller;

import java.time.LocalDate;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableFormat;
import it.orbita.shared.web.ApiPaths;
import it.orbita.shared.web.FileResponses;
import it.orbita.workforce.model.AttendanceView;
import it.orbita.workforce.service.AttendanceService;

/** Ore e assenze del mese da mandare a chi fa le paghe. */
@RestController
@RequestMapping(ApiPaths.WORKFORCE + "/attendance")
@Tag(name = "Personale - Presenze")
@PreAuthorize("hasAuthority('PERSONNEL_MANAGE')")
class AttendanceController {

    private final AttendanceService service;

    AttendanceController(AttendanceService service) {
        this.service = service;
    }

    @GetMapping("/{month}")
    @Operation(summary = "Ore e assenze dei dipendenti in un mese")
    DataTable table(@PathVariable LocalDate month, @RequestParam AttendanceView view) {
        return service.table(month, view);
    }

    @GetMapping(value = "/{month}/export", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @Operation(summary = "Le stesse ore in CSV o Excel")
    ResponseEntity<byte[]> export(
            @PathVariable LocalDate month, @RequestParam AttendanceView view, @RequestParam TableFormat format) {
        return FileResponses.attachment(service.export(month, view, format));
    }
}
