package it.orbita.billing.dto;

import java.util.List;

/** Pagina dell'elenco documenti, dal piu' recente. */
public record DocumentPageResponse(List<DocumentSummaryResponse> items, long total, int page, int size) {}
