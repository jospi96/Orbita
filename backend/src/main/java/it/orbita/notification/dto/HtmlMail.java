package it.orbita.notification.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Email con testo e HTML per una persona.
 *
 * @param referenceId oggetto a cui si riferisce, es. la newsletter: serve a contare gli esiti
 * @param text la stessa email senza grafica, per chi non legge l'HTML
 * @param unsubscribeUrl indirizzo a cui i programmi di posta mandano la disiscrizione in un clic
 */
public record HtmlMail(
        UUID tenantId,
        UUID referenceId,
        @Nullable String recipientName,
        String recipient,
        String subject,
        String text,
        String html,
        @Nullable String unsubscribeUrl) {}
