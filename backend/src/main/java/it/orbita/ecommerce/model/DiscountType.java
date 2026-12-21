package it.orbita.ecommerce.model;

/** Che cosa toglie uno sconto. */
public enum DiscountType {
    /** Percentuale sul totale dei prodotti interessati. */
    PERCENT,
    /** Importo fisso in euro IVA inclusa, al massimo il totale dei prodotti. */
    AMOUNT,
    /** Spedizione gratuita (il ritiro in sede resta al suo prezzo). */
    FREE_SHIPPING
}
