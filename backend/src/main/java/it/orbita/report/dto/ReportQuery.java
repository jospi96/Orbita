package it.orbita.report.dto;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import it.orbita.report.model.Granularity;

/**
 * Che cosa mostrare; ogni report usa solo i campi che gli servono.
 *
 * @param from primo giorno; nullo = 30 giorni che finiscono in {@code to}
 * @param to ultimo giorno, compreso; nullo = oggi
 * @param granularity intervalli delle vendite per periodo; nullo = scelti in base al periodo
 * @param days giorni senza vendite o alla scadenza; nullo = il valore solito del report
 */
public record ReportQuery(
        @Nullable LocalDate from,
        @Nullable LocalDate to,
        @Nullable Granularity granularity,
        @Nullable Integer days) {}
