package it.orbita.marketplace.channel;

import java.util.List;

import org.springframework.stereotype.Component;

/** Catalogo per le vetrine di Meta, letto da solo da Commerce Manager a un indirizzo segreto. */
@Component
class MetaCatalogFeed implements CatalogFeed {

    static final String CODE = "MARKETPLACE_META";
    private static final ProductFeedWriter.Dialect DIALECT =
            new ProductFeedWriter.Dialect(200, "in stock", "out of stock", true);

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public String displayName() {
        return "Facebook e Instagram";
    }

    @Override
    public String description() {
        return "Catalogo per le vetrine di Meta, letto da solo da Commerce Manager a un indirizzo segreto.";
    }

    @Override
    public String render(String shopName, String shopUrl, List<ChannelItem> items) {
        return ProductFeedWriter.write(DIALECT, shopName, shopUrl, items);
    }
}
