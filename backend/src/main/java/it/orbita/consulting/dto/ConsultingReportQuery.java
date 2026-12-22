package it.orbita.consulting.dto;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/**
 * Che cosa mostrare.
 *
 * @param from primo mese; nullo = lo stesso di {@code to}
 * @param to ultimo mese, compreso; nullo = quello corrente
 * @param weeks settimane da guardare avanti, solo per i consulenti liberi; nullo = 8
 */
public record ConsultingReportQuery(
        @Nullable LocalDate from,
        @Nullable LocalDate to,
        @Nullable Integer weeks) {}
