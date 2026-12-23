package it.orbita.workforce.dto;

import org.jspecify.annotations.Nullable;

/** Ferie e permessi di una persona a fine mese; nulli se non le spettano o non sono ancora contati. */
public record LeaveStatements(
        @Nullable LeaveStatement vacation, @Nullable LeaveStatement permits) {}
