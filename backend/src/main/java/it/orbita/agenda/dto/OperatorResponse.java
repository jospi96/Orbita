package it.orbita.agenda.dto;

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record OperatorResponse(
        UUID id,
        String displayName,
        int priority,
        boolean bookableOnline,
        boolean active,
        Set<UUID> locationIds,
        Set<UUID> categoryIds,
        Set<UUID> skillIds,
        @Nullable String color,
        @Nullable UUID userId) {}
