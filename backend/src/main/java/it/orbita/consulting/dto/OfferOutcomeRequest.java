package it.orbita.consulting.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Risposta che il cliente ha dato a voce o per email, scritta dall'azienda. */
public record OfferOutcomeRequest(
        @NotNull Boolean accepted,
        @Nullable @Size(max = 1000) String reason) {}
