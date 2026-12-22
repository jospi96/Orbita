package it.orbita.marketplace.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.ShopProduct;
import it.orbita.ecommerce.dto.StorefrontResponse;
import it.orbita.marketplace.dto.ChannelResponse;
import it.orbita.marketplace.dto.ChannelSetupDto;
import it.orbita.marketplace.dto.ListingPageResponse;
import it.orbita.marketplace.dto.SalePageResponse;
import it.orbita.marketplace.model.ListingStatus;
import it.orbita.product.dto.PublicCategory;

/** Canali esterni dell'azienda corrente. */
public interface MarketplaceService {

    List<ChannelResponse> channels();

    /** Sceglie cosa pubblicare e chiede un allineamento. */
    ChannelResponse update(String code, ChannelSetupDto request);

    /** Allinea il canale al prossimo giro, senza aspettare. */
    ChannelResponse requestSync(String code);

    /** Cambia l'indirizzo segreto del catalogo; quello vecchio smette di rispondere. */
    ChannelResponse changeFeedUrl(String code);

    ListingPageResponse listings(String code, @Nullable ListingStatus status, int page, int size);

    SalePageResponse sales(String code, int page, int size);

    List<StorefrontResponse> storefronts();

    /** Prodotti da scegliere: quelli indicati o, senza, i primi che corrispondono al testo. */
    List<ShopProduct> products(UUID storefrontId, List<UUID> ids, String text);

    List<PublicCategory> categories(UUID storefrontId);
}
