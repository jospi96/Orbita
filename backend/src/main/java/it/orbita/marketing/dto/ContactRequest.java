package it.orbita.marketing.dto;

import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Contatto aggiunto dall'azienda: riceve l'email per confermare l'iscrizione. */
public record ContactRequest(
        @NotNull UUID storefrontId,
        @NotBlank @Email @Size(max = 200) String email,
        @Nullable @Size(max = 100) String firstName,
        @Nullable @Size(max = 2) String language) {}
