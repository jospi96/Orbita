package it.orbita.consulting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Risposta del cliente dal link.
 *
 * @param note cosa non torna, se non conferma
 */
public record HoursAnswerRequest(
        @NotNull Boolean confirmed,
        @NotBlank @Size(max = 150) String name,
        @Nullable @Size(max = 1000) String note) {}
