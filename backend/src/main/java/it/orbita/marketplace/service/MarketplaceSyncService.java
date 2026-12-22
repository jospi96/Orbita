package it.orbita.marketplace.service;

/** Allinea i marketplace: scarica le vendite, poi aggiorna annunci, prezzi e giacenze. */
public interface MarketplaceSyncService {

    /** Allinea i canali di tutte le aziende che lo aspettano; restituisce quanti. */
    int syncDue();
}
