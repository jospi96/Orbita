package it.orbita.marketplace.channel;

import java.util.List;

import org.springframework.stereotype.Component;

/** Catalogo per Google Merchant Center, che lo legge da solo a un indirizzo segreto. */
@Component
class GoogleShoppingFeed implements CatalogFeed {

    static final String CODE = "MARKETPLACE_GOOGLE";
    private static final ProductFeedWriter.Dialect DIALECT =
            new ProductFeedWriter.Dialect(150, "in_stock", "out_of_stock", false);

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public String displayName() {
        return "Google Shopping";
    }

    @Override
    public String description() {
        return "Catalogo per Google Merchant Center, che lo legge da solo a un indirizzo segreto.";
    }

    @Override
    public String render(String shopName, String shopUrl, List<ChannelItem> items) {
        return ProductFeedWriter.write(DIALECT, shopName, shopUrl, items);
    }
}
