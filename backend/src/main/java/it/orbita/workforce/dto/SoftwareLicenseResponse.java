package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Una licenza con i suoi posti.
 *
 * @param used posti assegnati
 * @param requested posti di richieste approvate, non ancora assegnati
 * @param free posti che restano; negativo se ne vanno comprati altri
 * @param renewalDue vero se il rinnovo e' vicino o passato
 */
public record SoftwareLicenseResponse(
        UUID id,
        String name,
        @Nullable String supplier,
        int seats,
        int used,
        int requested,
        int free,
        @Nullable BigDecimal seatCost,
        @Nullable LocalDate renewsOn,
        int renewalMonths,
        boolean renewalDue,
        @Nullable String note,
        boolean active) {}
