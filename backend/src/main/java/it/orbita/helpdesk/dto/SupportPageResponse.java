package it.orbita.helpdesk.dto;

import java.util.List;

/** {@code open}: quante richieste aspettano una risposta dello staff, qualunque sia il filtro. */
public record SupportPageResponse(List<SupportSummaryResponse> items, long total, int page, int size, long open) {}
