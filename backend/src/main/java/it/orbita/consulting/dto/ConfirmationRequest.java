package it.orbita.consulting.dto;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Chiede al cliente di confermare le ore di una commessa in un mese. */
public record ConfirmationRequest(
        @NotNull UUID projectId,
        @NotNull LocalDate month,
        @NotBlank @Size(max = 150) String contactName,
        @NotBlank @Email @Size(max = 254) String contactEmail) {}
