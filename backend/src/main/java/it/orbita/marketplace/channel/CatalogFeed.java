package it.orbita.marketplace.channel;

import java.util.List;

/** Canale che legge il catalogo da un file. */
public interface CatalogFeed extends MarketplaceChannel {

    /** Scrive il file completo con gli articoli. */
    String render(String shopName, String shopUrl, List<ChannelItem> items);
}
