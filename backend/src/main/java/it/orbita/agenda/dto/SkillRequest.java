package it.orbita.agenda.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SkillRequest(@NotBlank @Size(max = 100) String name, UUID categoryId) {}
