package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.LeaveType;

/**
 * Giorno di una persona nel calendario.
 *
 * @param hours ore di lavoro previste, zero nei giorni di festa e di riposo
 * @param absenceHours ore di assenza approvate
 * @param holiday nome della festa
 */
public record WorkDay(
        LocalDate day,
        BigDecimal hours,
        BigDecimal absenceHours,
        @Nullable LeaveType absence,
        @Nullable String holiday) {}
