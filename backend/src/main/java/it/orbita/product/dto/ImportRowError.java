package it.orbita.product.dto;

/** Errore su una riga del CSV; la riga 1 e' l'intestazione. */
public record ImportRowError(int row, String message) {}
