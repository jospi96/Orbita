package it.orbita.ecommerce.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.MenuItemRepository;
import it.orbita.ecommerce.dao.ShopSettingsRepository;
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

    ShopServiceImpl(
            ShopSupportServiceImpl support,
            PublicCatalogService catalog,
            MenuItemRepository menuItems,
            TestimonialRepository testimonials,
            ShopSettingsRepository settings) {
        this.support = support;
        this.catalog = catalog;
        this.menuItems = menuItems;
        this.testimonials = testimonials;
        this.settings = settings;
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
                testimonials.findByStorefrontIdAndActiveTrueOrderByPositionAscCreatedAtAsc(storefront.getId()).stream()
                        .filter(t -> t.getLanguage() == null || t.getLanguage().equals(lang))
                        .map(ShopServiceImpl::toShop)
                        .toList(),
                rules.isAccountsEnabled(),
                rules.isAccountsEnabled() ? rules.getGoogleClientId() : null);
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
