package it.orbita.consulting.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Attivita' interna, che non si fattura.
 *
 * @param id nullo per una nuova
 * @param active falso se non si sceglie piu'; le ore gia' scritte restano
 */
public record ActivityDto(
        @Nullable UUID id,
        @NotBlank @Size(max = 100) String name,
        @NotNull Boolean active) {}
