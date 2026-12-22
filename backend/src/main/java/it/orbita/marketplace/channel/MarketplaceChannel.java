package it.orbita.marketplace.channel;

import it.orbita.extension.model.ExtensionType;
import it.orbita.extension.spi.ExtensionProvider;

/** Un canale esterno su cui pubblicare il catalogo. */
public interface MarketplaceChannel extends ExtensionProvider {

    @Override
    default ExtensionType type() {
        return ExtensionType.MARKETPLACE;
    }
}
