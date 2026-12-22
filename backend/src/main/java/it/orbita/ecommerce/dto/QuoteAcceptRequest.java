package it.orbita.ecommerce.dto;

/** Accettazione del preventivo; {@code revision} e' la versione che il cliente ha davanti. */
public record QuoteAcceptRequest(int revision) {}
