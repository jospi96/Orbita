package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.TimesheetStatus;

/** Mese di ore mandato da una persona del gruppo. */
public record TimesheetSummary(
        UUID id,
        String employeeName,
        LocalDate month,
        TimesheetStatus status,
        BigDecimal totalHours,
        @Nullable Instant submittedAt,
        @Nullable String decidedBy) {}
