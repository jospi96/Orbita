package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Nota spese approvata collegata a un lavoro, per chi gestisce quel lavoro.
 *
 * @param endsOn ultimo giorno, che decide il mese
 * @param rebillable parte da riaddebitare
 */
public record TargetExpense(
        UUID reportId,
        UUID targetId,
        UUID employeeId,
        String title,
        LocalDate endsOn,
        BigDecimal total,
        BigDecimal rebillable) {}
