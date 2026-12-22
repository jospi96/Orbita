package it.orbita.marketplace.channel;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Canale su cui Orbita scrive gli annunci. Ogni metodo riceve la configurazione dell'azienda e lancia
 * {@link it.orbita.marketplace.exception.ChannelException} se il canale rifiuta.
 */
public interface ListingChannel extends MarketplaceChannel {

    /** Crea l'annuncio o ne aggiorna la scheda, con prezzo e quantita'. */
    ListingRef publish(ChannelItem item, ListingRef known, Map<String, String> configuration);

    /** Aggiorna solo prezzo e quantita' di un annuncio gia' pubblicato. */
    void updateOffer(ChannelItem item, ListingRef known, Map<String, String> configuration);

    void withdraw(String sku, ListingRef known, Map<String, String> configuration);

    /** Righe vendute, o annullate, negli ordini cambiati da {@code since}. */
    List<ExternalSale> sales(Instant since, Map<String, String> configuration);
}
