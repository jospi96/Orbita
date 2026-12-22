package it.orbita.consulting.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Referente di un'azienda cliente. */
public record ClientContactDto(
        @NotBlank @Size(max = 150) String name,
        @Nullable @Size(max = 100) String jobTitle,
        @Nullable @Email @Size(max = 254) String email,
        @Nullable @Size(max = 30) String phone) {}
