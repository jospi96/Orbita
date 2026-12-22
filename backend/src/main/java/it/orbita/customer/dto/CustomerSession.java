package it.orbita.customer.dto;

import java.time.Instant;

/**
 * Accesso riuscito.
 *
 * @param token segreto da mandare nell'header {@code X-Shop-Account}
 */
public record CustomerSession(String token, Instant expiresAt, CustomerIdentity account) {}
