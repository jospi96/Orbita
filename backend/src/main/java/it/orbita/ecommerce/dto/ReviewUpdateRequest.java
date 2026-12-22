package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.ReviewStatus;

/** Decisione dell'azienda su una recensione, con l'eventuale risposta pubblica. */
public record ReviewUpdateRequest(
        @NotNull ReviewStatus status,
        @Nullable @Size(max = 2000) String reply,
        boolean showOnHome) {}
