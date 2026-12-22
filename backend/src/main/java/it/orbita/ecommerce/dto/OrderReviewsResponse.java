package it.orbita.ecommerce.dto;

import java.util.List;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.ReviewStatus;

/**
 * Prodotti dell'ordine che si possono recensire e recensioni gia' scritte.
 *
 * @param open falso se le recensioni sono disattivate o l'ordine non e' ancora partito
 */
public record OrderReviewsResponse(boolean open, boolean moderated, String author, List<Item> items) {

    /** Prodotto dell'ordine; {@code rating} e {@code status} ci sono se e' gia' recensito. */
    public record Item(
            String productCode,
            String title,
            @Nullable String imageUrl,
            @Nullable Integer rating,
            @Nullable ReviewStatus status) {}
}
