package it.orbita.marketing.dto;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.marketing.model.ContactSource;
import it.orbita.marketing.model.NewsletterStatus;

public record ContactResponse(
        UUID id,
        UUID storefrontId,
        String email,
        @Nullable String firstName,
        String language,
        NewsletterStatus newsletter,
        ContactSource source,
        @Nullable Instant requestedAt,
        @Nullable Instant confirmedAt,
        @Nullable Instant unsubscribedAt,
        boolean cartRemindersStopped,
        Instant createdAt) {}
