package it.orbita.ecommerce.dto;

import java.util.Set;

import it.orbita.ecommerce.model.OrderGap;

/**
 * Dati che mancano a un ordine di un marketplace.
 *
 * @param paid se il cliente ha gia' pagato sul marketplace; prima, i dati possono ancora arrivare da soli
 * @param missing cosa manca
 * @param billable se ci sono i dati per la fattura o il corrispettivo
 */
public record OrderGapsResponse(boolean paid, Set<OrderGap> missing, boolean billable) {}
