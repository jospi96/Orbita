package it.orbita.ecommerce.dto;

import java.util.List;
import java.util.UUID;

import it.orbita.product.dto.PublicCategory;

/**
 * Tutto cio' che serve a disegnare il negozio. {@code tenantId} permette al frontend di leggere
 * tema e immagini dell'azienda (come per la prenotazione online).
 */
public record ShopStorefrontResponse(
        UUID tenantId,
        UUID storefrontId,
        String name,
        String basePath,
        String language,
        List<String> languages,
        String currency,
        List<String> currencies,
        ShopFooter footer,
        List<ShopMenuNode> menu,
        List<PublicCategory> categories,
        List<ShopTestimonial> testimonials) {}
