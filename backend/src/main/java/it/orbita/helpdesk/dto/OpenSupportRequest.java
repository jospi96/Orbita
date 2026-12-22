package it.orbita.helpdesk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.helpdesk.model.SupportTopic;

/**
 * Nuova richiesta di assistenza.
 *
 * @param reference token dell'ordine o id dell'appuntamento, secondo {@code topic}; nullo per gli altri argomenti
 * @param language lingua in cui scrivere al cliente; italiano se manca
 */
public record OpenSupportRequest(
        @NotNull SupportTopic topic,
        @Nullable @Size(max = 100) String reference,
        @NotBlank @Size(max = 200) String subject,
        @NotBlank @Size(max = 4000) String message,
        @Nullable @Pattern(regexp = "[a-z]{2}") String language) {}
