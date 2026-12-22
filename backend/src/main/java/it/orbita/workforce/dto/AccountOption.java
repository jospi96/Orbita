package it.orbita.workforce.dto;

import java.util.UUID;

/** Account dell'azienda che si puo' collegare a una persona. */
public record AccountOption(UUID userId, String displayName, String email) {}
