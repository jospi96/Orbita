package it.orbita.agenda.dto;

import java.util.Set;
import java.util.UUID;

public record OperatorResponse(
        UUID id,
        String displayName,
        int priority,
        boolean bookableOnline,
        boolean active,
        Set<UUID> locationIds,
        Set<UUID> categoryIds,
        Set<UUID> skillIds) {}
