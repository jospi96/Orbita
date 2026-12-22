package it.orbita.ecommerce.dto;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * Accesso riuscito.
 *
 * @param token segreto da mandare nell'header {@code X-Shop-Account}
 * @param cartToken carrello da usare d'ora in poi (unito a quello che l'account aveva gia'); nullo se non c'e'
 */
public record ShopAccountSessionResponse(
        String token,
        Instant expiresAt,
        ShopAccountResponse account,
        @Nullable String cartToken) {}
