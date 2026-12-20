package it.orbita.ecommerce.dto;

import java.time.Instant;
import java.util.List;

public record ShopCart(
        String token,
        String currency,
        String language,
        Instant expiresAt,
        int itemCount,
        List<ShopCartLine> lines,
        ShopPrice subtotal) {}
