package it.orbita.ecommerce.dto;

import java.util.List;

/** Pagina dell'elenco ordini, dal piu' recente. */
public record OrderPageResponse(List<OrderSummaryResponse> items, long total, int page, int size) {}
