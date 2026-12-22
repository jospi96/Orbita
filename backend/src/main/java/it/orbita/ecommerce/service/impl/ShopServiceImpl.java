package it.orbita.ecommerce.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.MenuItemRepository;
import it.orbita.ecommerce.dao.ProductReviewRepository;
import it.orbita.ecommerce.dao.ShopSettingsRepository;
import it.orbita.ecommerce.dao.StorefrontRepository;
import it.orbita.ecommerce.dao.TestimonialRepository;
import it.orbita.ecommerce.dto.ShopFooter;
import it.orbita.ecommerce.dto.ShopMenuNode;
import it.orbita.ecommerce.dto.ShopProduct;
import it.orbita.ecommerce.dto.ShopProductPage;
import it.orbita.ecommerce.dto.ShopQuery;
import it.orbita.ecommerce.dto.ShopStorefrontResponse;
import it.orbita.ecommerce.dto.ShopTestimonial;
import it.orbita.ecommerce.entity.MenuItem;
import it.orbita.ecommerce.entity.ShopSettings;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.entity.Testimonial;
import it.orbita.ecommerce.model.MenuItemType;
import it.orbita.ecommerce.model.ReviewStatus;
import it.orbita.ecommerce.service.ShopService;
import it.orbita.product.dto.PublicCategory;
import it.orbita.product.dto.PublicFilters;
import it.orbita.product.dto.PublicProduct;
import it.orbita.product.dto.PublicProductPage;
import it.orbita.product.dto.PublicSearch;
import it.orbita.product.service.PublicCatalogService;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantContext;

@Service
@Transactional(readOnly = true)
class ShopServiceImpl implements ShopService {

    private final ShopSupportServiceImpl support;
    private final PublicCatalogService catalog;
    private final MenuItemRepository menuItems;
    private final TestimonialRepository testimonials;
    private final ShopSettingsRepository settings;
    private final ProductReviewRepository reviews;
    private final StorefrontRepository storefronts;

    ShopServiceImpl(
            ShopSupportServiceImpl support,
            PublicCatalogService catalog,
            MenuItemRepository menuItems,
            TestimonialRepository testimonials,
            ShopSettingsRepository settings,
            ProductReviewRepository reviews,
            StorefrontRepository storefronts) {
        this.support = support;
        this.catalog = catalog;
        this.menuItems = menuItems;
        this.testimonials = testimonials;
        this.settings = settings;
        this.reviews = reviews;
        this.storefronts = storefronts;
    }

    @Override
    public ShopStorefrontResponse storefront(String domain, @Nullable String language, @Nullable String currency) {
        Storefront storefront = support.storefront(domain);
        String lang = ShopSupportServiceImpl.language(storefront, language);
        List<PublicCategory> categories = catalog.categories(lang);
        ShopSettings rules = settings.findFirstByOrderByCreatedAtAsc().orElseGet(ShopSettings::new);
        return new ShopStorefrontResponse(
                TenantContext.require(),
                storefront.getId(),
                storefront.getName(),
                StorefrontAdminServiceImpl.mediaUrl(storefront.getHeroMediaId()),
                storefront.getBasePath(),
                lang,
                storefront.getLanguages(),
                ShopSupportServiceImpl.currency(storefront, currency),
                storefront.getCurrencies(),
                new ShopFooter(
                        storefront.getCompanyName(),
                        storefront.getVatId(),
                        storefront.getAddress(),
                        storefront.getEmail(),
                        storefront.getPhone(),
                        storefront.getFooterText()),
                menu(storefront, lang, categories),
                categories,
                opinions(storefront, lang, rules.isReviewsEnabled()),
                rules.isAccountsEnabled(),
                rules.isAccountsEnabled() ? rules.getGoogleClientId() : null,
                rules.isReviewsEnabled());
    }

    /** "Dicono di noi": le opinioni scritte dall'azienda e le recensioni che ha scelto per la home. */
    private List<ShopTestimonial> opinions(Storefront storefront, String language, boolean withReviews) {
        Stream<ShopTestimonial> written =
                testimonials.findByStorefrontIdAndActiveTrueOrderByPositionAscCreatedAtAsc(storefront.getId()).stream()
                        .filter(t -> t.getLanguage() == null || t.getLanguage().equals(language))
                        .map(ShopServiceImpl::toShop);
        Stream<ShopTestimonial> chosen = withReviews
                ? reviews
                        .findByStorefrontIdAndStatusAndShowOnHomeTrueOrderByPublishedAtDesc(
                                storefront.getId(), ReviewStatus.PUBLISHED)
                        .stream()
                        .filter(review -> review.getLanguage().equals(language))
                        .map(review -> new ShopTestimonial(
                                review.getAuthor(),
                                review.getProductTitle(),
                                Objects.requireNonNullElse(review.getBody(), ""),
                                review.getRating()))
                : Stream.empty();
        return Stream.concat(written, chosen).toList();
    }

    @Override
    public PublicFilters filters() {
        return catalog.filters();
    }

    @Override
    public ShopProductPage products(String domain, ShopQuery query) {
        Storefront storefront = support.storefront(domain);
        String lang = ShopSupportServiceImpl.language(storefront, query.language());
        String currency = ShopSupportServiceImpl.currency(storefront, query.currency());
        PublicProductPage page = catalog.search(new PublicSearch(
                query.query(),
                query.categoryId(),
                query.brandId(),
                query.valueIds(),
                query.minPrice() == null ? null : support.toEuros(query.minPrice(), currency),
                query.maxPrice() == null ? null : support.toEuros(query.maxPrice(), currency),
                query.sort(),
                lang,
                query.page(),
                query.size()));
        return new ShopProductPage(
                support.toShop(page.items(), currency), page.total(), page.page(), page.size(), currency);
    }

    @Override
    public ShopProduct product(String domain, String code, @Nullable String language, @Nullable String currency) {
        Storefront storefront = support.storefront(domain);
        String lang = ShopSupportServiceImpl.language(storefront, language);
        PublicProduct product =
                catalog.findByCode(code, lang).orElseThrow(() -> new ResourceNotFoundException("Prodotto", code));
        return support.toShop(List.of(product), ShopSupportServiceImpl.currency(storefront, currency))
                .getFirst();
    }

    @Override
    public List<ShopProduct> selection(UUID storefrontId, List<UUID> productIds, @Nullable String language) {
        Storefront storefront = byId(storefrontId);
        String lang = ShopSupportServiceImpl.language(storefront, language);
        return support.toShop(catalog.findAll(productIds, lang), storefront.getDefaultCurrency());
    }

    @Override
    public List<ShopProduct> find(UUID storefrontId, String text, int max) {
        Storefront storefront = byId(storefrontId);
        PublicSearch search = new PublicSearch(
                text,
                null,
                null,
                Set.of(),
                null,
                null,
                PublicSearch.PublicSort.TITLE,
                storefront.getDefaultLanguage(),
                0,
                max);
        return support.toShop(catalog.search(search).items(), storefront.getDefaultCurrency());
    }

    private Storefront byId(UUID storefrontId) {
        return storefronts
                .findById(storefrontId)
                .orElseThrow(() -> new ResourceNotFoundException("Insegna", storefrontId));
    }

    private List<ShopMenuNode> menu(Storefront storefront, String language, List<PublicCategory> categories) {
        List<MenuItem> all = menuItems.findByStorefrontIdOrderByPositionAsc(storefront.getId());
        Map<UUID, PublicCategory> categoryById = ShopSupportServiceImpl.indexBy(categories, PublicCategory::id);
        Map<UUID, PublicProduct> productById = catalog
                .findAll(
                        all.stream()
                                .filter(item -> item.getTargetId() != null)
                                .filter(item -> item.getType() == MenuItemType.PRODUCT)
                                .map(MenuItem::getTargetId)
                                .toList(),
                        language)
                .stream()
                .collect(Collectors.toMap(PublicProduct::id, p -> p));
        return children(all, null, storefront, language, categoryById, productById);
    }

    private static List<ShopMenuNode> children(
            List<MenuItem> all,
            @Nullable UUID parentId,
            Storefront storefront,
            String language,
            Map<UUID, PublicCategory> categories,
            Map<UUID, PublicProduct> products) {
        List<ShopMenuNode> nodes = new ArrayList<>();
        for (MenuItem item : all) {
            boolean here = parentId == null ? item.getParentId() == null : parentId.equals(item.getParentId());
            Optional<String> path = here ? path(item, categories, products) : Optional.empty();
            if (path.isEmpty()) {
                continue;
            }
            String label =
                    item.getLabels().getOrDefault(language, item.getLabels().get(storefront.getDefaultLanguage()));
            nodes.add(new ShopMenuNode(
                    label,
                    path.get(),
                    item.getType() == MenuItemType.LINK,
                    children(all, item.getId(), storefront, language, categories, products)));
        }
        return nodes;
    }

    /** Percorso della voce nel negozio; vuoto se la categoria o il prodotto di destinazione non c'e' piu'. */
    private static Optional<String> path(
            MenuItem item, Map<UUID, PublicCategory> categories, Map<UUID, PublicProduct> products) {
        UUID target = item.getTargetId();
        return switch (item.getType()) {
            case HOME -> Optional.of("");
            case LINK -> Optional.ofNullable(item.getUrl());
            case CATEGORY ->
                Optional.ofNullable(target == null ? null : categories.get(target))
                        .map(category -> "c/" + category.id() + "/" + category.slug());
            case PRODUCT ->
                Optional.ofNullable(target == null ? null : products.get(target))
                        .map(product -> "p/" + product.code() + "/" + product.slug());
        };
    }

    private static ShopTestimonial toShop(Testimonial t) {
        return new ShopTestimonial(t.getAuthor(), t.getRole(), t.getBody(), t.getRating());
    }
}
