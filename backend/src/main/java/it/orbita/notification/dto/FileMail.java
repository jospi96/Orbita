package it.orbita.notification.dto;

import java.util.List;
import java.util.UUID;

/**
 * Email con un file allegato, una per destinatario.
 *
 * @param referenceId oggetto a cui si riferisce, es. l'invio programmato di un report
 */
public record FileMail(
        UUID tenantId,
        UUID referenceId,
        List<String> recipients,
        String subject,
        String body,
        String fileName,
        String mediaType,
        byte[] content) {}
