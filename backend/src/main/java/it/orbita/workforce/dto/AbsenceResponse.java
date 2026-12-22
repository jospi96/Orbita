package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.AbsenceStatus;
import it.orbita.workforce.model.LeaveType;

/**
 * Assenza di una persona.
 *
 * @param hours ore chieste in un giorno solo; nullo = giornate intere
 * @param totalHours ore di lavoro che copre, senza feste e giorni di riposo
 * @param balance saldo di chi la chiede; solo per le richieste da approvare che lo scalano
 */
public record AbsenceResponse(
        UUID id,
        UUID employeeId,
        String employeeName,
        LeaveType type,
        LocalDate startsOn,
        LocalDate endsOn,
        @Nullable BigDecimal hours,
        BigDecimal totalHours,
        @Nullable String certificate,
        @Nullable String note,
        AbsenceStatus status,
        @Nullable String decidedBy,
        @Nullable String reason,
        @Nullable LeaveBalance balance) {}
