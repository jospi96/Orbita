package it.orbita.workforce.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Chi e' una persona, senza dati personali ne' economici. */
public record EmployeeSummary(
        UUID id,
        String name,
        @Nullable String jobTitle,
        @Nullable String skills,
        boolean active) {}
