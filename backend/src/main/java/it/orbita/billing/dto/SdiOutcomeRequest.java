package it.orbita.billing.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.billing.model.SdiStatus;

/** Esito dello SDI scritto a mano da chi carica il file sul portale dell'Agenzia delle Entrate. */
public record SdiOutcomeRequest(
        @NotNull SdiStatus status,
        @Nullable @Size(max = 1000) String message) {}
