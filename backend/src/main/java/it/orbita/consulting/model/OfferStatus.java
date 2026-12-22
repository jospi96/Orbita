package it.orbita.consulting.model;

/** Stato di un'offerta. "Scaduta" non e' uno stato: dipende dalla data di validita'. */
public enum OfferStatus {
    DRAFT,
    SENT,
    ACCEPTED,
    DECLINED,
    CANCELLED
}
