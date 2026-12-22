package it.orbita.consulting.controller;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;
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

import it.orbita.consulting.dto.ConsultingReportQuery;
import it.orbita.consulting.model.ConsultingReportType;
import it.orbita.consulting.service.ConsultingReportService;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableFormat;
import it.orbita.shared.web.ApiPaths;
import it.orbita.shared.web.FileResponses;

/** Margini, ore fatturabili e consulenti liberi, a schermo e come file. */
@RestController
@RequestMapping(ApiPaths.CONSULTING + "/reports/{type}")
@Tag(name = "Consulenza - Report")
@PreAuthorize("hasAnyAuthority('CONSULTING_MANAGE', 'CONSULTING_LEAD')")
class ConsultingReportController {

    private final ConsultingReportService service;

    ConsultingReportController(ConsultingReportService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Un report come tabella; i margini vogliono anche il permesso sugli stipendi")
    DataTable table(
            @PathVariable ConsultingReportType type,
            @RequestParam(required = false) @Nullable LocalDate from,
            @RequestParam(required = false) @Nullable LocalDate to,
            @RequestParam(required = false) @Nullable Integer weeks) {
        return service.table(type, new ConsultingReportQuery(from, to, weeks));
    }

    @GetMapping(value = "/export", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @Operation(summary = "Lo stesso report in CSV o Excel")
    ResponseEntity<byte[]> export(
            @PathVariable ConsultingReportType type,
            @RequestParam TableFormat format,
            @RequestParam(required = false) @Nullable LocalDate from,
            @RequestParam(required = false) @Nullable LocalDate to,
            @RequestParam(required = false) @Nullable Integer weeks) {
        return FileResponses.attachment(service.export(type, new ConsultingReportQuery(from, to, weeks), format));
    }
}
