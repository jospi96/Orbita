package it.orbita.marketplace.channel;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import it.orbita.product.dto.PublicOption;

/** Articolo di esempio per i test dei canali. */
final class ChannelItems {

    private ChannelItems() {}

    static ChannelItem shirt(String barcode) {
        return new ChannelItem(
                UUID.fromString("0a0a0a0a-0000-0000-0000-000000000001"),
                "MAGM",
                "MAG",
                "Maglietta & co",
                "Cotone <bio>",
                "https://negozio.example/shop/p/MAG/maglietta",
                List.of("https://negozio.example/a.png", "https://negozio.example/b.png"),
                new BigDecimal("20"),
                "EUR",
                4,
                "Marchio",
                barcode,
                List.of(new PublicOption(UUID.randomUUID(), "Taglia", UUID.randomUUID(), "M")),
                "15687");
    }
}
