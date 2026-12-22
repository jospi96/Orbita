package it.orbita.report.controller;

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

import it.orbita.report.dto.ReportScheduleRequest;
import it.orbita.report.dto.ReportScheduleResponse;
import it.orbita.report.service.ReportScheduleService;
import it.orbita.shared.web.ApiPaths;

/** Invio periodico dei report via email. */
@RestController
@RequestMapping(ApiPaths.REPORTS + "/schedules")
@Tag(name = "Report - Invii programmati")
@PreAuthorize("hasAuthority('REPORTS_VIEW')")
class ReportScheduleController {

    private final ReportScheduleService schedules;

    ReportScheduleController(ReportScheduleService schedules) {
        this.schedules = schedules;
    }

    @GetMapping
    @Operation(summary = "Invii programmati dell'azienda")
    List<ReportScheduleResponse> list() {
        return schedules.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Programma l'invio di un report")
    ReportScheduleResponse create(@Valid @RequestBody ReportScheduleRequest request) {
        return schedules.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica o sospende un invio")
    ReportScheduleResponse update(@PathVariable UUID id, @Valid @RequestBody ReportScheduleRequest request) {
        return schedules.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un invio")
    void delete(@PathVariable UUID id) {
        schedules.delete(id);
    }

    @PostMapping("/{id}/run")
    @Operation(summary = "Manda subito il report dell'ultimo periodo completo")
    ReportScheduleResponse sendNow(@PathVariable UUID id) {
        return schedules.sendNow(id);
    }
}
