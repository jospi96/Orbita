package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/**
 * Costo orario di una persona in un periodo, estremi compresi.
 *
 * @param to nullo = contratto senza fine
 */
public record CostPeriod(LocalDate from, @Nullable LocalDate to, BigDecimal hourlyCost) {

    public boolean covers(LocalDate day) {
        return !day.isBefore(from) && (to == null || !day.isAfter(to));
    }
}
