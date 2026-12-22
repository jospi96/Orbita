package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.ExpenseStatus;
import it.orbita.workforce.model.TripArea;

/**
 * Nota spese.
 *
 * @param allowance indennita' di trasferta in tutto
 * @param taxable parte del totale da tassare in busta paga
 * @param rebillable parte da riaddebitare al cliente
 */
public record ExpenseReportResponse(
        UUID id,
        String employeeName,
        String title,
        TripArea area,
        @Nullable String destination,
        LocalDate startsOn,
        LocalDate endsOn,
        @Nullable UUID targetId,
        @Nullable String targetLabel,
        BigDecimal allowanceDays,
        BigDecimal allowance,
        List<ExpenseItemResponse> items,
        BigDecimal total,
        BigDecimal taxable,
        BigDecimal rebillable,
        ExpenseStatus status,
        @Nullable String decidedBy,
        @Nullable String reason,
        @Nullable LocalDate reimbursedOn) {}
