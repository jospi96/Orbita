package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.LeaveType;

/**
 * Assenza da chiedere o registrare.
 *
 * @param hours ore di un solo giorno; nullo = giornate intere
 * @param certificate protocollo del certificato, solo per la malattia
 */
public record AbsenceRequest(
        @NotNull LeaveType type,
        @NotNull LocalDate startsOn,
        @NotNull LocalDate endsOn,
        @Nullable @DecimalMin("0.5") @DecimalMax("24") BigDecimal hours,
        @Nullable @Size(max = 50) String certificate,
        @Nullable @Size(max = 500) String note) {}
