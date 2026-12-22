package it.orbita.ecommerce.dto;

import java.util.List;

/** Pagina di recensioni; {@code pending} sono quelle da approvare in tutto il negozio. */
public record ReviewPageResponse(List<ReviewResponse> items, long total, int page, int size, long pending) {}
