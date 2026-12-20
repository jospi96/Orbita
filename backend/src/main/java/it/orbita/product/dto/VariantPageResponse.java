package it.orbita.product.dto;

import java.util.List;

/** Pagina di varianti, ordinate per codice. */
public record VariantPageResponse(List<VariantSummary> items, long total, int page, int size) {}
