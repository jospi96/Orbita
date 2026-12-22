package it.orbita.billing.spi;

import org.jspecify.annotations.Nullable;

import it.orbita.billing.model.SdiStatus;

/** Esito definitivo: consegnata, non recapitata o scartata, con il motivo dello scarto. */
public record SdiOutcome(SdiStatus status, @Nullable String message) {}
