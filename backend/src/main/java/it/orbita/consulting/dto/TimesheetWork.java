package it.orbita.consulting.dto;

import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Lavoro su cui si possono scrivere ore, senza tariffe.
 *
 * @param project numero e titolo della commessa; nullo per un'attivita' interna
 * @param open falso se non accetta ore nuove, perche' la commessa o l'attivita' e' chiusa
 */
public record TimesheetWork(
        UUID id,
        @Nullable String project,
        @Nullable String clientName,
        String name,
        @Nullable LocalDate startsOn,
        @Nullable LocalDate endsOn,
        boolean open) {}
