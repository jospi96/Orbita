package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.WorkUnit;

/**
 * Riga di una commessa con il suo totale a budget.
 *
 * @param usedHours ore mandate o approvate
 * @param used le stesse ore nell'unita' della riga; nullo se il budget non e' in ore o giornate
 */
public record ProjectLineResponse(
        UUID id,
        @Nullable UUID employeeId,
        @Nullable String employeeName,
        String description,
        WorkUnit unit,
        BigDecimal rate,
        BigDecimal budget,
        @Nullable LocalDate startsOn,
        @Nullable LocalDate endsOn,
        @Nullable Integer allocationPercent,
        BigDecimal total,
        BigDecimal usedHours,
        @Nullable BigDecimal used) {}
