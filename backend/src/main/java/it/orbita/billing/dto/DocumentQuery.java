package it.orbita.billing.dto;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import it.orbita.billing.model.DocumentType;
import it.orbita.billing.model.SdiStatus;

/** Filtri dell'elenco; i valori nulli non filtrano. */
public record DocumentQuery(
        @Nullable DocumentType type,
        @Nullable SdiStatus status,
        @Nullable LocalDate from,
        @Nullable LocalDate to,
        @Nullable String text) {}
