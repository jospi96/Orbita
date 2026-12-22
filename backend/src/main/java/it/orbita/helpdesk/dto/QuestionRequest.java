package it.orbita.helpdesk.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Domanda dalla home. Di chi e' entrato con il suo account valgono il nome e l'email dell'account.
 *
 * @param language lingua in cui scrivere al cliente; italiano se manca
 */
public record QuestionRequest(
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Email @Size(max = 200) String email,
        @NotBlank @Size(max = 4000) String message,
        @Nullable @Pattern(regexp = "[a-z]{2}") String language) {}
