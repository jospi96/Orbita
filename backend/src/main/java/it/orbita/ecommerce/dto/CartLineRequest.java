package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Nuova quantita' della variante nel carrello; zero la toglie. */
public record CartLineRequest(@Min(0) @Max(99) int quantity) {}
