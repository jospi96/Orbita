package it.orbita.identity.dto;

import java.util.UUID;

/** Profilo personalizzato assegnato a un membro. */
public record ProfileSummary(UUID id, String name) {}
