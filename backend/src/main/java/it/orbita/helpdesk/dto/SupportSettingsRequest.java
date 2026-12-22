package it.orbita.helpdesk.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * @param staffEmail dove arrivano le domande dei clienti; vuoto per mandarle agli amministratori
 * @param assistantEnabled se alle domande standard risponde l'assistente automatico
 * @param assistantNotes informazioni pubbliche per l'assistente, es. parcheggio e pagamenti accettati
 */
public record SupportSettingsRequest(
        @Nullable @Email @Size(max = 200) String staffEmail,
        @NotNull Boolean assistantEnabled,
        @Nullable @Size(max = 3000) String assistantNotes) {}
