package it.orbita.payroll.controller;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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

import it.orbita.payroll.dto.PayrollMonthResponse;
import it.orbita.payroll.dto.PayrollSettingsDto;
import it.orbita.payroll.dto.SlipDifference;
import it.orbita.payroll.service.PayrollMonthService;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableFormat;
import it.orbita.shared.web.ApiPaths;
import it.orbita.shared.web.FileResponses;

/** Chiusura dei mesi, correzioni, Libro unico e dati dell'azienda per i cedolini. */
@RestController
@RequestMapping(ApiPaths.PAYROLL)
@Tag(name = "Chiusura cedolini")
@PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
class PayrollMonthController {

    private final PayrollMonthService service;

    PayrollMonthController(PayrollMonthService service) {
        this.service = service;
    }

    @GetMapping("/months/{month}/state")
    @Operation(summary = "Se un mese e' aperto, chiuso o pubblicato")
    PayrollMonthResponse state(@PathVariable LocalDate month) {
        return service.state(month);
    }

    @PostMapping("/months/{month}/close")
    @Operation(summary = "Chiude il mese: i cedolini non cambiano piu'")
    PayrollMonthResponse close(@PathVariable LocalDate month) {
        return service.close(month);
    }

    @PostMapping("/months/{month}/reopen")
    @Operation(summary = "Annulla la chiusura dell'ultimo mese, se non e' pubblicato")
    PayrollMonthResponse reopen(@PathVariable LocalDate month) {
        return service.reopen(month);
    }

    @PostMapping("/months/{month}/publish")
    @Operation(summary = "Mostra ai dipendenti i cedolini del mese chiuso")
    PayrollMonthResponse publish(@PathVariable LocalDate month) {
        return service.publish(month);
    }

    @GetMapping("/months/{month}/differences")
    @Operation(summary = "Cosa cambierebbe nel mese chiuso con i dati di adesso")
    List<SlipDifference> differences(@PathVariable LocalDate month) {
        return service.differences(month);
    }

    @PostMapping("/months/{month}/corrections")
    @Operation(summary = "Aggiunge le differenze al primo mese aperto e restituisce quelle rimaste")
    List<SlipDifference> correct(@PathVariable LocalDate month) {
        return service.correct(month);
    }

    @GetMapping("/months/{month}/totals")
    @Operation(summary = "Totali del mese per versamenti e dichiarazioni")
    DataTable totals(@PathVariable LocalDate month) {
        return service.totals(month);
    }

    @GetMapping(value = "/months/{month}/totals/export", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @Operation(summary = "Gli stessi totali in CSV o Excel")
    ResponseEntity<byte[]> export(@PathVariable LocalDate month, @RequestParam TableFormat format) {
        return FileResponses.attachment(service.export(month, format));
    }

    @GetMapping(value = "/months/{month}/register", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Libro unico del lavoro del mese chiuso")
    ResponseEntity<byte[]> register(@PathVariable LocalDate month) {
        return FileResponses.attachment(service.register(month));
    }

    @GetMapping("/settings")
    @Operation(summary = "Dati dell'azienda sui cedolini e inizio ufficiale")
    PayrollSettingsDto settings() {
        return service.settings();
    }

    @PutMapping("/settings")
    @Operation(summary = "Cambia i dati dell'azienda sui cedolini")
    PayrollSettingsDto updateSettings(@Valid @RequestBody PayrollSettingsDto request) {
        return service.updateSettings(request);
    }
}
