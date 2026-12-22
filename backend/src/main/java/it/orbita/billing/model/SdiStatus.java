package it.orbita.billing.model;

/** Percorso di un documento verso lo SDI. */
public enum SdiStatus {
    /** Emesso, ancora da inviare. */
    READY,
    SENT,
    DELIVERED,
    /** Accettato dallo SDI ma non recapitato: e' emesso, il cliente lo trova nella sua area riservata. */
    UNDELIVERED,
    /** Non emesso per il fisco: va corretto e inviato di nuovo con lo stesso numero. */
    REJECTED;

    /** Vero se il documento si puo' ancora correggere. */
    public boolean isCorrectable() {
        return this == READY || this == REJECTED;
    }
}
