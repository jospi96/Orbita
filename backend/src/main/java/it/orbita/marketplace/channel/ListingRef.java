package it.orbita.marketplace.channel;

import org.jspecify.annotations.Nullable;

/**
 * Identificativi di un annuncio sul canale.
 *
 * @param id annuncio pubblicato (numero dell'inserzione eBay, ASIN di Amazon)
 * @param offerId offerta collegata, dove il canale le distingue dall'annuncio
 */
public record ListingRef(@Nullable String id, @Nullable String offerId) {

    public static final ListingRef NONE = new ListingRef(null, null);
}
