package it.orbita.marketing.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.marketing.model.CampaignStatus;

/**
 * Newsletter con lo stato dell'invio.
 *
 * @param audience iscritti che la riceverebbero adesso
 * @param recipients iscritti a cui si e' gia' scritto
 * @param delivered email spedite
 * @param failed email non riuscite
 */
public record CampaignResponse(
        UUID id,
        UUID storefrontId,
        String subject,
        String body,
        @Nullable String language,
        List<UUID> productIds,
        CampaignStatus status,
        @Nullable Instant scheduledAt,
        @Nullable Instant startedAt,
        @Nullable Instant sentAt,
        long audience,
        int recipients,
        long delivered,
        long failed,
        Instant createdAt) {}
