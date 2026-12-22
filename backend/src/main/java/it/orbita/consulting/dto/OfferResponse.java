package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.OfferStatus;

/**
 * Offerta vista dall'azienda.
 *
 * @param expired mandata e non piu' accettabile dal link
 * @param url link del cliente; nullo se l'indirizzo dell'app non e' configurato
 * @param projectId commessa nata dall'accettazione
 */
public record OfferResponse(
        UUID id,
        String number,
        String token,
        @Nullable String url,
        OfferStatus status,
        boolean expired,
        UUID clientId,
        String clientName,
        @Nullable UUID managerId,
        String contactName,
        String contactEmail,
        String title,
        @Nullable LocalDate startsOn,
        @Nullable LocalDate endsOn,
        LocalDate validUntil,
        @Nullable String message,
        @Nullable String terms,
        @Nullable String internalNote,
        List<OfferLineResponse> lines,
        BigDecimal total,
        @Nullable Instant sentAt,
        @Nullable Instant answeredAt,
        @Nullable String answeredBy,
        @Nullable String declineReason,
        @Nullable UUID projectId) {}
