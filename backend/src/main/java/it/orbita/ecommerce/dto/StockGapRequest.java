package it.orbita.ecommerce.dto;

/** {@code unload}: vero per riprovare lo scarico, falso se la merce e' gia' stata sistemata a mano. */
public record StockGapRequest(boolean unload) {}
