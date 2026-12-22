package it.orbita.marketing.dto;

import java.util.List;

/** Pagina di contatti; {@code subscribed} sono gli iscritti confermati di tutte le insegne. */
public record ContactPageResponse(List<ContactResponse> items, long total, int page, int size, long subscribed) {}
