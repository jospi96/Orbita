package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.TimesheetStatus;
import it.orbita.workforce.dto.WorkDay;

/**
 * Ore di una persona in un mese, con il suo calendario.
 *
 * @param id nullo se non ha ancora scritto niente
 * @param month primo giorno del mese
 * @param expectedHours ore del mese tolte feste e assenze approvate
 */
public record TimesheetResponse(
        @Nullable UUID id,
        UUID employeeId,
        String employeeName,
        LocalDate month,
        TimesheetStatus status,
        @Nullable String decidedBy,
        @Nullable String reason,
        List<WorkDay> days,
        List<TimesheetWork> works,
        List<TimeEntryDto> entries,
        BigDecimal expectedHours,
        BigDecimal totalHours) {}
