package it.orbita.marketplace.model;

/** Come un canale riceve i prodotti. */
public enum ChannelKind {
    /** Il canale legge un file a un indirizzo segreto (Google, Meta). */
    FEED,
    /** Orbita scrive gli annunci sul canale e ne legge le vendite (eBay, Amazon). */
    LISTINGS
}
