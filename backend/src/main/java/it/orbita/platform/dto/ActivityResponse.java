package it.orbita.platform.dto;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Voce del registro attivita': chi, quando, su quale salone e cosa e' cambiato. */
public record ActivityResponse(
        UUID id,
        Instant occurredAt,
        @Nullable UUID actorId,
        String actorName,
        @Nullable UUID tenantId,
        String action,
        String summary) {}
