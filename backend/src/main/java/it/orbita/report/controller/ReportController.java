package it.orbita.report.controller;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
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

import it.orbita.report.dto.DashboardResponse;
import it.orbita.report.dto.ReportFile;
import it.orbita.report.dto.ReportQuery;
import it.orbita.report.dto.ReportTable;
import it.orbita.report.model.Granularity;
import it.orbita.report.model.ReportFormat;
import it.orbita.report.model.ReportType;
import it.orbita.report.service.DashboardService;
import it.orbita.report.service.ReportService;
import it.orbita.shared.web.ApiPaths;

/** Statistiche, report ed esportazioni (Admin/Manager con REPORTS_VIEW). */
@RestController
@RequestMapping(ApiPaths.REPORTS)
@Tag(name = "Report")
@PreAuthorize("hasAuthority('REPORTS_VIEW')")
class ReportController {

    private final ReportService reports;
    private final DashboardService dashboards;

    ReportController(ReportService reports, DashboardService dashboards) {
        this.reports = reports;
        this.dashboards = dashboards;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Totali, andamento e classifiche del periodo, con il confronto col periodo prima")
    DashboardResponse dashboard(
            @RequestParam(required = false) @Nullable LocalDate from,
            @RequestParam(required = false) @Nullable LocalDate to) {
        return dashboards.dashboard(new ReportQuery(from, to, null, null));
    }

    @GetMapping("/tables/{type}")
    @Operation(summary = "Un report come tabella")
    ReportTable table(
            @PathVariable ReportType type,
            @RequestParam(required = false) @Nullable LocalDate from,
            @RequestParam(required = false) @Nullable LocalDate to,
            @RequestParam(required = false) @Nullable Granularity granularity,
            @RequestParam(required = false) @Nullable Integer days) {
        return reports.table(type, new ReportQuery(from, to, granularity, days));
    }

    @GetMapping(value = "/tables/{type}/export", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @Operation(summary = "Lo stesso report in CSV o Excel")
    ResponseEntity<byte[]> export(
            @PathVariable ReportType type,
            @RequestParam ReportFormat format,
            @RequestParam(required = false) @Nullable LocalDate from,
            @RequestParam(required = false) @Nullable LocalDate to,
            @RequestParam(required = false) @Nullable Granularity granularity,
            @RequestParam(required = false) @Nullable Integer days) {
        ReportFile file = reports.export(type, new ReportQuery(from, to, granularity, days), format);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mediaType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(file.name())
                                .build()
                                .toString())
                .body(file.content());
    }
}
