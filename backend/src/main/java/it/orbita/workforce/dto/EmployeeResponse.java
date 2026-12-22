package it.orbita.workforce.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.EmployeeKind;

/** Scheda di una persona, senza dati economici. */
public record EmployeeResponse(
        UUID id,
        EmployeeKind kind,
        String firstName,
        String lastName,
        @Nullable String email,
        @Nullable String phone,
        @Nullable String taxCode,
        @Nullable String vatNumber,
        @Nullable String jobTitle,
        @Nullable String skills,
        @Nullable UUID managerId,
        @Nullable UUID userId,
        @Nullable String notes,
        boolean active) {}
