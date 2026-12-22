package it.orbita.marketplace.service.impl;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dto.ShopProduct;
import it.orbita.ecommerce.dto.StorefrontResponse;
import it.orbita.ecommerce.service.MarketplaceOrderService;
import it.orbita.ecommerce.service.ShopLinkService;
import it.orbita.ecommerce.service.ShopService;
import it.orbita.ecommerce.service.StorefrontAdminService;
import it.orbita.marketplace.channel.CatalogFeed;
import it.orbita.marketplace.channel.MarketplaceChannel;
import it.orbita.marketplace.dao.ChannelSetupRepository;
import it.orbita.marketplace.dao.ListingRepository;
import it.orbita.marketplace.dto.ChannelResponse;
import it.orbita.marketplace.dto.ChannelSetupDto;
import it.orbita.marketplace.dto.ListingPageResponse;
import it.orbita.marketplace.dto.ListingResponse;
import it.orbita.marketplace.entity.ChannelSetup;
import it.orbita.marketplace.entity.Listing;
import it.orbita.marketplace.exception.MarketplaceErrorCode;
import it.orbita.marketplace.model.ChannelKind;
import it.orbita.marketplace.model.ListingStatus;
import it.orbita.marketplace.service.MarketplaceService;
import it.orbita.product.dto.PublicCategory;
import it.orbita.product.service.PublicCatalogService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.web.ApiPaths;

@Service
@Transactional(readOnly = true)
class MarketplaceServiceImpl implements MarketplaceService {

    private static final int MAX_PAGE = 100;
    private static final int MAX_FOUND = 8;

    private final ChannelSetupRepository setups;
    private final ListingRepository listings;
    private final MarketplaceOrderService orders;
    private final ChannelRegistryServiceImpl channels;
    private final StorefrontAdminService storefronts;
    private final ShopLinkService links;
    private final ShopService shop;
    private final PublicCatalogService catalog;
    private final ActivityLog activities;

    MarketplaceServiceImpl(
            ChannelSetupRepository setups,
            ListingRepository listings,
            MarketplaceOrderService orders,
            ChannelRegistryServiceImpl channels,
            StorefrontAdminService storefronts,
            ShopLinkService links,
            ShopService shop,
            PublicCatalogService catalog,
            ActivityLog activities) {
        this.setups = setups;
        this.listings = listings;
        this.orders = orders;
        this.channels = channels;
        this.storefronts = storefronts;
        this.links = links;
        this.shop = shop;
        this.catalog = catalog;
        this.activities = activities;
    }

    @Override
    public List<ChannelResponse> channels() {
        return channels.all().stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public ChannelResponse update(String code, ChannelSetupDto request) {
        MarketplaceChannel channel = channels.get(code);
        storefronts.get(request.storefrontId());
        if (links.root(request.storefrontId()).isEmpty()) {
            throw new BusinessRuleException(
                    MarketplaceErrorCode.INVALID_CHANNEL,
                    "L'insegna non ha un dominio: senza, gli annunci non avrebbero un link");
        }
        ChannelSetup setup = setups.findByCode(code).orElseGet(() -> new ChannelSetup(code, newToken()));
        setup.update(request.storefrontId(), request.allProducts(), request.productIds(), request.stockBuffer());
        setup.mapCategories(request.categories());
        setup.requestSync();
        setups.save(setup);
        activities.record("MARKETPLACE_CHANGED", "Prodotti su " + channel.displayName() + " modificati");
        return toResponse(channel);
    }

    @Override
    @Transactional
    public ChannelResponse requestSync(String code) {
        MarketplaceChannel channel = channels.get(code);
        setup(code).requestSync();
        return toResponse(channel);
    }

    @Override
    @Transactional
    public ChannelResponse changeFeedUrl(String code) {
        MarketplaceChannel channel = channels.get(code);
        setup(code).changeFeedToken(newToken());
        activities.record("MARKETPLACE_CHANGED", "Indirizzo del catalogo " + channel.displayName() + " cambiato");
        return toResponse(channel);
    }

    @Override
    public ListingPageResponse listings(String code, @Nullable ListingStatus status, int page, int size) {
        channels.get(code);
        PageRequest pageable = page(page, size);
        Page<Listing> found = setups.findByCode(code)
                .map(setup -> status == null
                        ? listings.findByChannelIdOrderByTitleAscSkuAsc(setup.getId(), pageable)
                        : listings.findByChannelIdAndStatusOrderByTitleAscSkuAsc(setup.getId(), status, pageable))
                .orElseGet(Page::empty);
        return new ListingPageResponse(
                found.getContent().stream()
                        .map(MarketplaceServiceImpl::toResponse)
                        .toList(),
                found.getTotalElements(),
                pageable.getPageNumber(),
                pageable.getPageSize());
    }

    @Override
    public List<StorefrontResponse> storefronts() {
        return storefronts.list();
    }

    @Override
    public List<ShopProduct> products(UUID storefrontId, List<UUID> ids, String text) {
        return ids.isEmpty() ? shop.find(storefrontId, text, MAX_FOUND) : shop.selection(storefrontId, ids, null);
    }

    @Override
    public List<PublicCategory> categories(UUID storefrontId) {
        return catalog.categories(storefronts.get(storefrontId).defaultLanguage());
    }

    private ChannelSetup setup(String code) {
        return setups.findByCode(code)
                .orElseThrow(() -> new BusinessRuleException(
                        MarketplaceErrorCode.INVALID_CHANNEL, "Scegli prima cosa pubblicare"));
    }

    private static PageRequest page(int page, int size) {
        return PageRequest.of(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE));
    }

    /** Indirizzo lungo e casuale: chi non lo riceve non lo indovina. */
    private static String newToken() {
        byte[] value = new byte[24];
        new SecureRandom().nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private ChannelResponse toResponse(MarketplaceChannel channel) {
        ChannelSetup setup = setups.findByCode(channel.code()).orElse(null);
        ChannelKind kind = channel instanceof CatalogFeed ? ChannelKind.FEED : ChannelKind.LISTINGS;
        boolean enabled = channels.configuration(channel.code()).isPresent();
        if (setup == null) {
            return new ChannelResponse(
                    channel.code(),
                    channel.displayName(),
                    channel.description(),
                    kind,
                    enabled,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false,
                    0,
                    0,
                    0);
        }
        UUID storefrontId = Objects.requireNonNull(setup.getStorefrontId());
        return new ChannelResponse(
                channel.code(),
                channel.displayName(),
                channel.description(),
                kind,
                enabled,
                new ChannelSetupDto(
                        storefrontId,
                        setup.isAllProducts(),
                        setup.getProductIds(),
                        setup.getStockBuffer(),
                        setup.getCategories()),
                kind == ChannelKind.FEED ? feedUrl(storefrontId, setup.getFeedToken()) : null,
                setup.getFeedReadAt(),
                setup.getLastSyncAt(),
                setup.getLastError(),
                setup.isSyncRequested(),
                listings.countByChannelIdAndStatus(setup.getId(), ListingStatus.PUBLISHED),
                listings.countByChannelIdAndStatus(setup.getId(), ListingStatus.ERROR),
                orders.countToComplete(channel.code()));
    }

    private @Nullable String feedUrl(UUID storefrontId, String token) {
        return links.root(storefrontId)
                .map(root -> root + ApiPaths.FEEDS + "/" + token + ".xml")
                .orElse(null);
    }

    private static ListingResponse toResponse(Listing listing) {
        return new ListingResponse(
                listing.getVariantId(),
                listing.getSku(),
                listing.getTitle(),
                listing.getStatus(),
                listing.getExternalId(),
                listing.getQuantity(),
                listing.getPrice(),
                listing.getError(),
                listing.getSyncedAt());
    }
}
