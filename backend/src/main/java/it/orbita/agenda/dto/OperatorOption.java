package it.orbita.agenda.dto;

import java.util.UUID;

/** Operatore selezionabile dal cliente. */
public record OperatorOption(UUID id, String displayName) {}
