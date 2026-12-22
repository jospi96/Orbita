package it.orbita.ecommerce.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Carrello lasciato a meta' da un cliente che si puo' avvisare.
 *
 * @param changedAt ultima modifica
 * @param lines righe ancora in vendita, con i prezzi di oggi
 */
public record AbandonedCart(
        UUID cartId,
        String token,
        UUID storefrontId,
        String language,
        String email,
        @Nullable String firstName,
        Instant changedAt,
        List<ShopCartLine> lines,
        ShopPrice subtotal) {}
