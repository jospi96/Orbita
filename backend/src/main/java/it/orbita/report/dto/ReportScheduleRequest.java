package it.orbita.report.dto;

import java.util.List;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import it.orbita.report.model.ReportFormat;
import it.orbita.report.model.ReportFrequency;
import it.orbita.report.model.ReportType;

/** Invio programmato di un report. */
public record ReportScheduleRequest(
        @NotNull ReportType type,
        @NotNull ReportFormat format,
        @NotNull ReportFrequency frequency,
        @NotEmpty @Size(max = 10) List<@NotBlank @Email @Size(max = 90) String> recipients,
        boolean enabled) {}
