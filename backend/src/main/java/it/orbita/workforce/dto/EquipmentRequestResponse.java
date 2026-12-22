package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.EquipmentKind;
import it.orbita.workforce.model.EquipmentRequestStatus;
import it.orbita.workforce.model.EquipmentUrgency;

/**
 * Una richiesta di dotazione.
 *
 * @param estimatedCost nullo se non si conosce, e nella propria area personale
 * @param approvedBy il responsabile, quando serve o e' servito anche l'amministratore
 * @param supplyNote dove si trova l'ordine di quello che manca
 * @param ready vero se approvata e da consegnare subito: pezzo messo da parte o posto libero
 * @param decidable vero se puo' rispondere chi ha fatto l'accesso
 */
public record EquipmentRequestResponse(
        UUID id,
        UUID employeeId,
        String employeeName,
        EquipmentKind kind,
        @Nullable UUID variantId,
        @Nullable UUID licenseId,
        String name,
        String motive,
        EquipmentUrgency urgency,
        @Nullable BigDecimal estimatedCost,
        LocalDate askedOn,
        EquipmentRequestStatus status,
        @Nullable String approvedBy,
        @Nullable String decidedBy,
        @Nullable String reason,
        @Nullable String supplyNote,
        boolean ready,
        boolean decidable) {}
