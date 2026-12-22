package it.orbita.marketplace.service.impl;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriUtils;

import it.orbita.ecommerce.dto.ShopProduct;
import it.orbita.ecommerce.dto.ShopVariant;
import it.orbita.ecommerce.service.ShopLinkService;
import it.orbita.ecommerce.service.ShopService;
import it.orbita.ecommerce.service.StorefrontAdminService;
import it.orbita.inventory.dto.Availability;
import it.orbita.inventory.service.StockService;
import it.orbita.marketplace.channel.ChannelItem;
import it.orbita.marketplace.entity.ChannelSetup;
import it.orbita.product.dto.PublicProductPage;
import it.orbita.product.dto.PublicSearch;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.model.ProductType;
import it.orbita.product.service.PublicCatalogService;
import it.orbita.product.service.VariantLookupService;

/** Prepara gli articoli da pubblicare: schede dell'insegna, prezzi e pezzi vendibili adesso. */
@Service
@Transactional(readOnly = true)
class ChannelCatalogServiceImpl {

    /** Per i prodotti senza limite di giacenza i canali vogliono comunque un numero. */
    private static final int UNLIMITED = 50;

    private static final int MAX_QUANTITY = 999;
    private static final int PAGE = 60;
    private static final int MAX_PRODUCTS = 5000;

    private final ShopService shop;
    private final ShopLinkService links;
    private final StorefrontAdminService storefronts;
    private final PublicCatalogService catalog;
    private final VariantLookupService variants;
    private final StockService stock;

    ChannelCatalogServiceImpl(
            ShopService shop,
            ShopLinkService links,
            StorefrontAdminService storefronts,
            PublicCatalogService catalog,
            VariantLookupService variants,
            StockService stock) {
        this.shop = shop;
        this.links = links;
        this.storefronts = storefronts;
        this.catalog = catalog;
        this.variants = variants;
        this.stock = stock;
    }

    /** @param skus codice sul canale per ogni variante */
    List<ChannelItem> items(ChannelSetup setup, Function<VariantSummary, String> skus) {
        UUID storefrontId = Objects.requireNonNull(setup.getStorefrontId());
        String root = links.root(storefrontId).orElse("");
        String page = links.page(storefrontId, "/p/").orElse("");
        List<ShopProduct> products = products(setup, storefrontId);
        List<UUID> ids = products.stream()
                .flatMap(product -> product.variants().stream())
                .map(ShopVariant::id)
                .toList();
        Map<UUID, VariantSummary> details =
                variants.find(ids).stream().collect(Collectors.toMap(VariantSummary::id, Function.identity()));
        Map<UUID, Availability> availability = stock.availability(ids).stream()
                .collect(Collectors.toMap(Availability::variantId, Function.identity()));
        List<ChannelItem> items = new ArrayList<>();
        for (ShopProduct product : products) {
            for (ShopVariant variant : product.variants()) {
                VariantSummary detail = details.get(variant.id());
                if (detail != null) {
                    items.add(new ChannelItem(
                            variant.id(),
                            skus.apply(detail),
                            product.code(),
                            product.title(),
                            description(product),
                            page + UriUtils.encodePathSegment(product.code(), StandardCharsets.UTF_8) + "/"
                                    + product.slug(),
                            images(product, variant.id(), root),
                            variant.price().amount(),
                            variant.price().currency(),
                            quantity(availability.get(variant.id()), setup.getStockBuffer()),
                            product.brand(),
                            detail.barcode(),
                            variant.options(),
                            category(product, setup)));
                }
            }
        }
        return items;
    }

    /** Solo merce da spedire: marketplace e cataloghi non accettano file, licenze e servizi. */
    private List<ShopProduct> products(ChannelSetup setup, UUID storefrontId) {
        List<UUID> ids = setup.isAllProducts() ? published(storefrontId) : List.copyOf(setup.getProductIds());
        return ids.isEmpty()
                ? List.of()
                : shop.selection(storefrontId, ids, null).stream()
                        .filter(product -> product.type() == ProductType.PHYSICAL)
                        .toList();
    }

    private List<UUID> published(UUID storefrontId) {
        String language = storefronts.get(storefrontId).defaultLanguage();
        List<UUID> ids = new ArrayList<>();
        for (int page = 0; ids.size() < MAX_PRODUCTS; page++) {
            PublicProductPage found = catalog.search(new PublicSearch(
                    null, null, null, Set.of(), null, null, PublicSearch.PublicSort.TITLE, language, page, PAGE));
            found.items().forEach(product -> ids.add(product.id()));
            if (found.items().isEmpty() || (page + 1L) * found.size() >= found.total()) {
                break;
            }
        }
        return ids;
    }

    private static String description(ShopProduct product) {
        String text = product.description();
        return text == null || text.isBlank() ? product.title() : text;
    }

    private static List<String> images(ShopProduct product, UUID variantId, String root) {
        return product.images().stream()
                .filter(image -> image.variantId() == null || image.variantId().equals(variantId))
                .sorted(Comparator.comparing(image -> image.variantId() == null))
                .map(image -> image.url().startsWith("/") ? root + image.url() : image.url())
                .toList();
    }

    private static int quantity(@Nullable Availability availability, int buffer) {
        Integer available = availability == null ? Integer.valueOf(0) : availability.available();
        return available == null ? UNLIMITED : Math.clamp((long) available - buffer, 0, MAX_QUANTITY);
    }

    private static @Nullable String category(ShopProduct product, ChannelSetup setup) {
        return product.categoryIds().stream()
                .map(setup.getCategories()::get)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }
}
