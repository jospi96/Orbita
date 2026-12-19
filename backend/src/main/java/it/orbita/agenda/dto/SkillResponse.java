package it.orbita.agenda.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record SkillResponse(UUID id, String name, @Nullable UUID categoryId, boolean active) {}
