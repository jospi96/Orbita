package it.orbita.integration.dto;

/** Chiave appena creata: {@code secret} si vede solo questa volta. */
public record ApiKeyCreatedResponse(ApiKeyResponse key, String secret) {}
