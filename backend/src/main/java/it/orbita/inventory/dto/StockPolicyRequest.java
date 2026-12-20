package it.orbita.inventory.dto;

/**
 * Regole di magazzino di un prodotto.
 *
 * @param trackStock se falso la giacenza e' illimitata (tipico dei prodotti virtuali)
 * @param allowBackorder vendita sotto zero (preordine) quando la merce finisce
 * @param trackLots lotti: il carico indica il lotto, la vendita preleva dal lotto che scade prima
 * @param trackExpiry scadenze dei lotti (attiva anche i lotti)
 * @param trackSerials un numero di serie per ogni pezzo caricato
 */
public record StockPolicyRequest(
        boolean trackStock, boolean allowBackorder, boolean trackLots, boolean trackExpiry, boolean trackSerials) {}
