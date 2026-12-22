package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.ProjectStatus;

/**
 * Commessa con chi ci lavora, tariffe e budget.
 *
 * @param budgetAlert vero se almeno una riga ha usato quasi tutto il budget
 * @param confirmHours il cliente conferma le ore prima della fattura
 */
public record ProjectResponse(
        UUID id,
        String number,
        ProjectStatus status,
        UUID clientId,
        String clientName,
        @Nullable UUID offerId,
        @Nullable UUID managerId,
        @Nullable String managerName,
        String title,
        @Nullable String purchaseOrder,
        @Nullable LocalDate startsOn,
        @Nullable LocalDate endsOn,
        @Nullable String notes,
        boolean confirmHours,
        List<ProjectLineResponse> lines,
        BigDecimal total,
        boolean budgetAlert) {}
