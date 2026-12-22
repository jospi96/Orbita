package it.orbita.helpdesk.dto;

import java.util.UUID;

/** Ordine o appuntamento del cliente a cui si riferisce la richiesta, es. "Ordine W-00012". */
public record SupportReference(UUID id, String label) {}
