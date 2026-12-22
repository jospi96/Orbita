/**
 * Modulo Marketplace: pubblica i prodotti su marketplace e cataloghi esterni e ne tiene allineate le
 * giacenze. Ogni canale e' un'estensione; aggiungerne uno vuol dire scrivere un'altra
 * {@link it.orbita.marketplace.channel.ListingChannel} o {@link it.orbita.marketplace.channel.CatalogFeed}.
 */
@ApplicationModule(displayName = "Marketplace")
package it.orbita.marketplace;

import org.springframework.modulith.ApplicationModule;
