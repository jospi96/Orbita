package it.orbita.ecommerce.model;

/** Come si applica l'IVA a una vendita, secondo il paese di destinazione e il tipo di cliente. */
public enum VatTreatment {
    /** IVA italiana, con l'aliquota del prodotto. */
    DOMESTIC,
    /** IVA del paese di destinazione (vendite a distanza ai privati UE, regime OSS). */
    DESTINATION,
    /** Senza IVA, con il codice natura che spiega perche' (esportazioni, cessioni intracomunitarie). */
    EXEMPT
}
