package it.orbita.inventory.dto;

/**
 * Regole di magazzino di un prodotto.
 *
 * @param trackStock se falso la giacenza e' illimitata (tipico dei prodotti virtuali)
 * @param allowBackorder vendita sotto zero (preordine) quando la merce finisce
 */
public record StockPolicyRequest(boolean trackStock, boolean allowBackorder) {}
