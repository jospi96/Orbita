package it.orbita.helpdesk.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.helpdesk.model.SupportStatus;
import it.orbita.helpdesk.model.SupportTopic;

/**
 * Richiesta come la vede lo staff, con i recapiti del cliente.
 *
 * @param guest aperta senza account: l'email non e' verificata
 */
public record SupportRequestResponse(
        UUID id,
        String number,
        SupportTopic topic,
        @Nullable UUID referenceId,
        @Nullable String referenceLabel,
        String subject,
        SupportStatus status,
        boolean guest,
        String customerName,
        String customerEmail,
        @Nullable String customerPhone,
        Instant openedAt,
        Instant lastMessageAt,
        @Nullable Instant closedAt,
        List<SupportMessageResponse> messages) {}
