package it.orbita.consulting.controller;

import java.time.LocalDate;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.consulting.dto.TimesheetRequest;
import it.orbita.consulting.dto.TimesheetResponse;
import it.orbita.consulting.service.TimesheetService;
import it.orbita.shared.web.ApiPaths;

/** Le ore di chi ha fatto l'accesso. Il mese si indica con un suo giorno qualsiasi. */
@RestController
@RequestMapping(ApiPaths.CONSULTING + "/my-timesheets/{month}")
@Tag(name = "Consulenza - Le mie ore")
@PreAuthorize("hasAuthority('TIMESHEET_OWN')")
class MyTimesheetController {

    private final TimesheetService service;

    MyTimesheetController(TimesheetService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Le mie ore di un mese, con feste e assenze")
    TimesheetResponse mine(@PathVariable LocalDate month) {
        return service.mine(month);
    }

    @PutMapping
    @Operation(summary = "Salva tutte le ore di un mese")
    TimesheetResponse save(@PathVariable LocalDate month, @Valid @RequestBody TimesheetRequest request) {
        return service.save(month, request);
    }

    @PostMapping("/submit")
    @Operation(summary = "Manda le ore al responsabile")
    TimesheetResponse submit(@PathVariable LocalDate month) {
        return service.submit(month);
    }

    @PostMapping("/withdraw")
    @Operation(summary = "Riprende le ore prima della risposta")
    TimesheetResponse withdraw(@PathVariable LocalDate month) {
        return service.withdraw(month);
    }
}
