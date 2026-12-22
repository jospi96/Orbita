package it.orbita.workforce.dto;

import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.EmployeeKind;

/**
 * Scheda di una persona.
 *
 * @param managerId responsabile, un'altra persona della stessa azienda
 * @param userId account dell'azienda con cui la persona entra in Orbita
 */
public record EmployeeRequest(
        @NotNull EmployeeKind kind,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Nullable @Email @Size(max = 254) String email,
        @Nullable @Size(max = 30) String phone,
        @Nullable @Size(max = 16) String taxCode,
        @Nullable @Size(max = 30) String vatNumber,
        @Nullable @Size(max = 150) String jobTitle,
        @Nullable @Size(max = 1000) String skills,
        @Nullable UUID managerId,
        @Nullable UUID userId,
        @Nullable @Size(max = 2000) String notes,
        @NotNull Boolean active) {}
