package it.orbita.helpdesk.dto;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.helpdesk.model.SupportStatus;
import it.orbita.helpdesk.model.SupportTopic;

/** Riga dell'elenco delle richieste nel gestionale. */
public record SupportSummaryResponse(
        UUID id,
        String number,
        SupportTopic topic,
        @Nullable String referenceLabel,
        String subject,
        SupportStatus status,
        String customerName,
        Instant lastMessageAt) {}
