package it.orbita.workforce.dto;

import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.EquipmentKind;
import it.orbita.workforce.model.ReturnOutcome;

/**
 * Una dotazione in uso o restituita.
 *
 * @param renewsOn scadenza della licenza
 * @param leavesOn ultimo giorno di contratto della persona, se ne ha uno
 * @param dueBack vero se la persona non lavora piu' per l'azienda o sta per smettere
 */
public record AssignedEquipmentResponse(
        UUID id,
        UUID employeeId,
        String employeeName,
        EquipmentKind kind,
        String name,
        @Nullable String serial,
        @Nullable LocalDate renewsOn,
        String reference,
        @Nullable String note,
        LocalDate assignedOn,
        String assignedBy,
        @Nullable LocalDate confirmedOn,
        @Nullable LocalDate leavesOn,
        boolean dueBack,
        @Nullable LocalDate returnedOn,
        @Nullable String returnedTo,
        @Nullable ReturnOutcome outcome,
        @Nullable String returnNote) {}
