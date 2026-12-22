package it.orbita.notification.sender;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.notification.model.NotificationTemplate;

/**
 * Messaggio pronto per l'invio su un canale. {@code subject} e {@code body} contengono il testo
 * finito, sia dei messaggi diretti sia degli avvisi sugli appuntamenti.
 */
public record OutgoingMessage(
        UUID notificationId,
        UUID tenantId,
        NotificationTemplate template,
        @Nullable UUID appointmentId,
        Recipient recipient,
        @Nullable String subject,
        @Nullable String body,
        @Nullable File attachment,
        @Nullable Html html) {

    /** Versione HTML dell'email, con l'indirizzo di disiscrizione se e' commerciale. */
    public record Html(String content, @Nullable String unsubscribeUrl) {}

    /** File allegato all'email. */
    public record File(String name, String mediaType, byte[] content) {}

    /** A chi va il messaggio: conta il recapito del canale usato. */
    public record Recipient(
            String name, @Nullable String email, @Nullable String phone) {}
}
