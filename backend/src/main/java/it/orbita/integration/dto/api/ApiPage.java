package it.orbita.integration.dto.api;

import java.util.List;

/** Pagina di un elenco; {@code page} parte da 0. */
public record ApiPage<T>(List<T> items, long total, int page, int size) {}
