package it.orbita.report.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.report.model.ReportFormat;
import it.orbita.report.model.ReportFrequency;
import it.orbita.report.model.ReportType;

/**
 * Invio programmato.
 *
 * @param nextRunOn giorno del prossimo invio, dalle 7 del mattino
 * @param lastError perche' l'ultimo tentativo non e' riuscito
 */
public record ReportScheduleResponse(
        UUID id,
        ReportType type,
        String title,
        ReportFormat format,
        ReportFrequency frequency,
        List<String> recipients,
        boolean enabled,
        LocalDate nextRunOn,
        @Nullable Instant lastRunAt,
        @Nullable String lastError) {}
