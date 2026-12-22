package it.orbita.consulting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Risposta del cliente dal link.
 *
 * @param revision versione dell'offerta che il cliente ha davanti
 * @param name chi risponde per l'azienda cliente
 * @param reason motivo del rifiuto, facoltativo
 */
public record OfferAnswerRequest(
        @NotNull Integer revision,
        @NotNull Boolean accepted,
        @NotBlank @Size(max = 150) String name,
        @Nullable @Size(max = 1000) String reason) {}
