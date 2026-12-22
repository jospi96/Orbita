package it.orbita.workforce.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.ReturnOutcome;

/** Fine dell'uso di una dotazione. */
public record GiveBackRequest(
        @NotNull ReturnOutcome outcome,
        @Nullable @Size(max = 500) String note) {}
