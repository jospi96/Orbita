package it.orbita.ecommerce.dto;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.OrderChannel;
import it.orbita.ecommerce.model.OrderStatus;

/**
 * Filtri dell'elenco ordini; quelli nulli non contano.
 *
 * @param text numero (anche del marketplace), email o cognome
 * @param marketplace codice di un marketplace, es. {@code MARKETPLACE_EBAY}
 * @param toComplete solo gli ordini a cui l'operatore deve aggiungere dei dati
 */
public record OrderQuery(
        @Nullable OrderStatus status,
        @Nullable String text,
        @Nullable OrderChannel channel,
        @Nullable String marketplace,
        boolean toComplete) {

    public static OrderQuery of(@Nullable OrderStatus status, @Nullable String text) {
        return new OrderQuery(status, text, null, null, false);
    }
}
