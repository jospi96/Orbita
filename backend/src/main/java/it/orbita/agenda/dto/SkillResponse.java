package it.orbita.agenda.dto;

import java.util.UUID;

public record SkillResponse(UUID id, String name, UUID categoryId, boolean active) {}
