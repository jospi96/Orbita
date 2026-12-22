package it.orbita.workforce.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Risposta a una richiesta, con il motivo se e' un no. */
public record DecisionRequest(
        @NotNull Boolean approved,
        @Nullable @Size(max = 500) String reason) {}
