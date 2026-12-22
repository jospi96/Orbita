package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/**
 * Ore di un giorno su un lavoro.
 *
 * @param workId riga di commessa o attivita' interna, come nei lavori del mese
 */
public record TimeEntryDto(
        @NotNull LocalDate day,
        @NotNull UUID workId,
        @NotNull @DecimalMin("0.5") @DecimalMax("24") BigDecimal hours) {}
