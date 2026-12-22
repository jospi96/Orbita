package it.orbita.helpdesk.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.helpdesk.model.SupportStatus;
import it.orbita.helpdesk.model.SupportTopic;

/** Richiesta come la vede il cliente che l'ha aperta. */
public record CustomerSupportResponse(
        UUID id,
        String number,
        SupportTopic topic,
        @Nullable String referenceLabel,
        String subject,
        SupportStatus status,
        boolean operatorRequested,
        Instant openedAt,
        Instant lastMessageAt,
        List<SupportMessageResponse> messages) {}
