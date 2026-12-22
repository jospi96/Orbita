package it.orbita.ecommerce.dto;

/** Passi dell'evasione che si fanno a mano; la spedizione ha una chiamata sua, con il tracking. */
public enum OrderStep {
    START_PROCESSING,
    READY_FOR_PICKUP,
    DELIVERED
}
