package it.orbita.ecommerce.dto;

/** Uno sconto applicato, con la sua etichetta (nome della regola o codice) e quanto toglie. */
public record DiscountLine(String label, ShopPrice amount) {}
