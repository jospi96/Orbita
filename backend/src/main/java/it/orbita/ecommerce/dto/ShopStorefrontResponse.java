package it.orbita.ecommerce.dto;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.dto.PublicCategory;

/**
 * Tutto cio' che serve a disegnare il negozio. {@code tenantId} permette al frontend di leggere
 * tema e immagini dell'azienda (come per la prenotazione online).
 *
 * @param heroImageUrl immagine della home al posto del nome dell'insegna; nulla se non c'e'
 * @param accountsEnabled se il cliente puo' registrarsi
 * @param reviewsEnabled se si vedono e si scrivono recensioni dei prodotti
 * @param googleClientId client ID per "Accedi con Google"; nullo se non e' configurato
 */
public record ShopStorefrontResponse(
        UUID tenantId,
        UUID storefrontId,
        String name,
        @Nullable String heroImageUrl,
        String basePath,
        String language,
        List<String> languages,
        String currency,
        List<String> currencies,
        ShopFooter footer,
        List<ShopMenuNode> menu,
        List<PublicCategory> categories,
        List<ShopTestimonial> testimonials,
        boolean accountsEnabled,
        @Nullable String googleClientId,
        boolean reviewsEnabled) {}
