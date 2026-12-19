package it.orbita.agenda.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record ServiceResponse(
        UUID id,
        String name,
        UUID categoryId,
        BigDecimal price,
        int durationMinutes,
        boolean bookableOnline,
        List<ServicePhaseDto> phases,
        Set<UUID> requiredSkillIds) {}
