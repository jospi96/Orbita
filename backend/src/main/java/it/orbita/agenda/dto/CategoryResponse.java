package it.orbita.agenda.dto;

import java.util.UUID;

public record CategoryResponse(UUID id, String name, int sortOrder, boolean active) {}
