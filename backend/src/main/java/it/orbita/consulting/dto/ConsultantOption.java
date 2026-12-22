package it.orbita.consulting.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Persona da proporre in un'offerta o assegnare a una commessa. */
public record ConsultantOption(
        UUID id,
        String name,
        @Nullable String jobTitle,
        @Nullable String skills,
        boolean active) {}
