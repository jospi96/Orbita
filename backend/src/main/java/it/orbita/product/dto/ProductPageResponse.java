package it.orbita.product.dto;

import java.util.List;

/** Pagina dell'elenco prodotti. */
public record ProductPageResponse(List<ProductSummaryResponse> items, long total, int page, int size) {}
