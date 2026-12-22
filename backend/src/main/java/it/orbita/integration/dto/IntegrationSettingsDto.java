package it.orbita.integration.dto;

/** Interruttori dell'API pubblica e dei webhook. */
public record IntegrationSettingsDto(boolean apiEnabled, boolean webhooksEnabled) {}
