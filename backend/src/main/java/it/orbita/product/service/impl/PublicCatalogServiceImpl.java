package it.orbita.product.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.product.dao.AttributeValueRepository;
import it.orbita.product.dao.BrandRepository;
import it.orbita.product.dao.ProductAttributeRepository;
import it.orbita.product.dao.ProductCategoryRepository;
import it.orbita.product.dao.ProductImageRepository;
import it.orbita.product.dao.ProductRepository;
import it.orbita.product.dao.ProductSpecifications;
import it.orbita.product.dao.ProductVariantRepository;
import it.orbita.product.dto.PublicCategory;
import it.orbita.product.dto.PublicFilters;
import it.orbita.product.dto.PublicImage;
import it.orbita.product.dto.PublicOption;
import it.orbita.product.dto.PublicProduct;
import it.orbita.product.dto.PublicProductPage;
import it.orbita.product.dto.PublicSearch;
import it.orbita.product.dto.PublicVariant;
import it.orbita.product.entity.AttributeValue;
import it.orbita.product.entity.Brand;
import it.orbita.product.entity.Product;
import it.orbita.product.entity.ProductAttribute;
import it.orbita.product.entity.ProductImage;
import it.orbita.product.entity.ProductTranslation;
import it.orbita.product.entity.ProductVariant;
import it.orbita.product.model.ProductStatus;
import it.orbita.product.service.CatalogSettingsService;
import it.orbita.product.service.PublicCatalogService;
import it.orbita.shared.util.Slugs;
import it.orbita.shared.util.Strings;

/**
 * Catalogo visto dal negozio. I filtri su attributi e prezzo si applicano in memoria sui prodotti
 * pubblicati (dopo quelli su testo, categoria e marchio fatti dal database): va bene per cataloghi di
 * qualche migliaio di articoli, oltre servira' un indice di ricerca.
 */
@Service
@Transactional(readOnly = true)
class PublicCatalogServiceImpl implements PublicCatalogService {

    private static final int MAX_PAGE_SIZE = 60;
    /** Parole considerate nella ricerca: un testo lunghissimo non deve generare una query enorme. */
    private static final int MAX_WORDS = 8;

    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final ProductCategoryRepository categories;
    private final BrandRepository brands;
    private final ProductAttributeRepository attributes;
    private final AttributeValueRepository values;
    private final ProductImageRepository images;
    private final CatalogSettingsService settings;

    PublicCatalogServiceImpl(
            ProductRepository products,
            ProductVariantRepository variants,
            ProductCategoryRepository categories,
            BrandRepository brands,
            ProductAttributeRepository attributes,
            AttributeValueRepository values,
            ProductImageRepository images,
            CatalogSettingsService settings) {
        this.products = products;
        this.variants = variants;
        this.categories = categories;
        this.brands = brands;
        this.attributes = attributes;
        this.values = values;
        this.images = images;
        this.settings = settings;
    }

    @Override
    public List<PublicCategory> categories(String language) {
        return categories.findAllByOrderBySortOrderAscNameAsc().stream()
                .map(category -> {
                    String name = category.nameIn(language);
                    return new PublicCategory(
                            category.getId(), name, Slugs.of(name), category.getParentId(), category.getSortOrder());
                })
                .toList();
    }

    @Override
    public PublicFilters filters() {
        // Solo quello che porta a un prodotto in vendita: bozze e articoli tolti non devono comparire.
        Set<UUID> usedBrands = products.publishedBrandIds();
        Set<UUID> usedValues = variants.publishedValueIds();
        List<PublicFilters.Brand> brandList = brands.findAllByOrderByNameAsc().stream()
                .filter(brand -> usedBrands.contains(brand.getId()))
                .map(brand -> new PublicFilters.Brand(brand.getId(), brand.getName()))
                .toList();
        Map<UUID, List<AttributeValue>> valuesByAttribute = values.findAllByOrderBySortOrderAscValueAsc().stream()
                .filter(value -> usedValues.contains(value.getId()))
                .collect(Collectors.groupingBy(AttributeValue::getAttributeId));
        List<PublicFilters.Attribute> attributeList = attributes.findAllByOrderBySortOrderAscNameAsc().stream()
                .filter(attribute -> valuesByAttribute.containsKey(attribute.getId()))
                .map(attribute -> new PublicFilters.Attribute(
                        attribute.getId(),
                        attribute.getName(),
                        valuesByAttribute.get(attribute.getId()).stream()
                                .map(value -> new PublicFilters.Value(value.getId(), value.getValue()))
                                .toList()))
                .toList();
        return new PublicFilters(brandList, attributeList);
    }

    @Override
    public PublicProductPage search(PublicSearch search) {
        List<Specification<Product>> filters = new ArrayList<>();
        filters.add(ProductSpecifications.hasStatus(ProductStatus.PUBLISHED));
        String text = Strings.trimToNull(search.query());
        if (text != null) {
            // Ogni parola puo' stare in un campo diverso: "seta viva shampoo" unisce marchio e titolo.
            Arrays.stream(text.split("\\s+"))
                    .distinct()
                    .limit(MAX_WORDS)
                    .map(word -> ProductSpecifications.matches(word).or(ProductSpecifications.brandMatches(word)))
                    .forEach(filters::add);
        }
        if (search.categoryId() != null) {
            filters.add(ProductSpecifications.inAnyCategory(withDescendants(search.categoryId())));
        }
        if (search.brandId() != null) {
            filters.add((root, query, cb) -> cb.equal(root.get("brandId"), search.brandId()));
        }
        List<PublicProduct> found = assemble(products.findAll(Specification.allOf(filters)), search.language()).stream()
                .filter(product -> matchesVariants(product, search))
                .sorted(comparator(search))
                .toList();
        int size = Math.clamp(search.size(), 1, MAX_PAGE_SIZE);
        int page = Math.max(search.page(), 0);
        int from = Math.min(page * size, found.size());
        return new PublicProductPage(
                found.subList(from, Math.min(from + size, found.size())), found.size(), page, size);
    }

    @Override
    public Optional<PublicProduct> findByCode(String code, String language) {
        return products.findByCodeIgnoreCase(code)
                .filter(product -> product.getStatus() == ProductStatus.PUBLISHED)
                .flatMap(
                        product -> assemble(List.of(product), language).stream().findFirst());
    }

    @Override
    public List<PublicProduct> findAll(List<UUID> productIds, String language) {
        List<Product> published = products.findAllById(productIds).stream()
                .filter(product -> product.getStatus() == ProductStatus.PUBLISHED)
                .toList();
        Map<UUID, PublicProduct> byId = assemble(published, language).stream()
                .collect(Collectors.toMap(PublicProduct::id, Function.identity()));
        return productIds.stream()
                .map(byId::get)
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    @Override
    public Optional<PublicProduct> findByVariant(UUID variantId, String language) {
        return variants.findById(variantId)
                .filter(ProductVariant::isActive)
                .flatMap(variant -> products.findById(variant.getProductId()))
                .filter(product -> product.getStatus() == ProductStatus.PUBLISHED)
                .flatMap(
                        product -> assemble(List.of(product), language).stream().findFirst());
    }

    private Set<UUID> withDescendants(UUID categoryId) {
        Map<UUID, List<UUID>> children = new HashMap<>();
        categories.findAll().forEach(category -> {
            if (category.getParentId() != null) {
                children.computeIfAbsent(category.getParentId(), key -> new ArrayList<>())
                        .add(category.getId());
            }
        });
        Set<UUID> result = new HashSet<>();
        List<UUID> pending = new ArrayList<>(List.of(categoryId));
        while (!pending.isEmpty()) {
            UUID current = pending.removeFirst();
            if (result.add(current)) {
                pending.addAll(children.getOrDefault(current, List.of()));
            }
        }
        return result;
    }

    private List<PublicProduct> assemble(List<Product> list, String language) {
        if (list.isEmpty()) {
            return List.of();
        }
        String fallback = settings.get().defaultLanguage();
        List<UUID> ids = list.stream().map(Product::getId).toList();
        Map<UUID, List<ProductVariant>> variantsByProduct = variants.findByProductIdIn(ids).stream()
                .filter(ProductVariant::isActive)
                .sorted(Comparator.comparing(ProductVariant::getCode))
                .collect(Collectors.groupingBy(ProductVariant::getProductId));
        Map<UUID, List<ProductImage>> imagesByProduct =
                images.findByProductIdInOrderByPositionAscCreatedAtAsc(ids).stream()
                        .collect(Collectors.groupingBy(ProductImage::getProductId));
        Map<UUID, AttributeValue> valueById = values
                .findAllById(variantsByProduct.values().stream()
                        .flatMap(List::stream)
                        .flatMap(variant -> variant.getValueIds().stream())
                        .collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(AttributeValue::getId, Function.identity()));
        Map<UUID, ProductAttribute> attributeById =
                attributes.findAll().stream().collect(Collectors.toMap(ProductAttribute::getId, Function.identity()));
        Map<UUID, String> brandNames =
                brands.findAll().stream().collect(Collectors.toMap(Brand::getId, Brand::getName));
        return list.stream()
                .filter(product -> variantsByProduct.containsKey(product.getId()))
                .map(product -> {
                    ProductTranslation translation = product.translation(language)
                            .or(() -> product.translation(fallback))
                            .or(() -> product.getTranslations().stream().findFirst())
                            .orElse(null);
                    String title = translation == null ? product.getCode() : translation.getTitle();
                    List<PublicVariant> publicVariants = variantsByProduct.get(product.getId()).stream()
                            .map(variant -> new PublicVariant(
                                    variant.getId(),
                                    variant.getCode(),
                                    variant.getPrice(),
                                    new LinkedHashMap<>(variant.getFixedPrices()),
                                    options(variant, valueById, attributeById, product),
                                    variant.getWeightGrams()))
                            .toList();
                    List<PublicImage> publicImages = imagesByProduct.getOrDefault(product.getId(), List.of()).stream()
                            .map(image -> new PublicImage(
                                    ProductImageServiceImpl.MEDIA_URL + image.getMediaId(),
                                    image.getVariantId(),
                                    image.getAlt()))
                            .toList();
                    return new PublicProduct(
                            product.getId(),
                            product.getCode(),
                            title,
                            Slugs.of(title),
                            translation == null ? null : translation.getDescription(),
                            product.getType(),
                            product.getBrandId(),
                            product.getBrandId() == null ? null : brandNames.get(product.getBrandId()),
                            product.getVatRate(),
                            List.copyOf(product.getCategoryIds()),
                            publicImages,
                            publicVariants);
                })
                .toList();
    }

    private static List<PublicOption> options(
            ProductVariant variant,
            Map<UUID, AttributeValue> valueById,
            Map<UUID, ProductAttribute> attributeById,
            Product product) {
        List<PublicOption> options = new ArrayList<>();
        for (UUID attributeId : product.getAttributeIds()) {
            ProductAttribute attribute = attributeById.get(attributeId);
            variant.getValueIds().stream()
                    .map(valueById::get)
                    .filter(value -> value != null && value.getAttributeId().equals(attributeId))
                    .findFirst()
                    .ifPresent(value -> options.add(
                            new PublicOption(attributeId, attribute.getName(), value.getId(), value.getValue())));
        }
        return options;
    }

    /** Il prodotto resta se almeno una variante rispetta insieme prezzo e scelte di attributo. */
    private boolean matchesVariants(PublicProduct product, PublicSearch search) {
        Map<UUID, Set<UUID>> wanted = new HashMap<>();
        if (!search.valueIds().isEmpty()) {
            values.findAllById(search.valueIds())
                    .forEach(value -> wanted.computeIfAbsent(value.getAttributeId(), key -> new HashSet<>())
                            .add(value.getId()));
        }
        return product.variants().stream().anyMatch(variant -> {
            if (search.minPrice() != null && variant.price().compareTo(search.minPrice()) < 0) {
                return false;
            }
            if (search.maxPrice() != null && variant.price().compareTo(search.maxPrice()) > 0) {
                return false;
            }
            return wanted.entrySet().stream()
                    .allMatch(entry -> variant.options().stream()
                            .anyMatch(option -> option.attributeId().equals(entry.getKey())
                                    && entry.getValue().contains(option.valueId())));
        });
    }

    private static Comparator<PublicProduct> comparator(PublicSearch search) {
        Comparator<PublicProduct> byTitle =
                Comparator.comparing(product -> product.title().toLowerCase());
        return switch (search.sort()) {
            case TITLE, NEWEST -> byTitle;
            case PRICE_ASC ->
                Comparator.comparing(PublicCatalogServiceImpl::minPrice).thenComparing(byTitle);
            case PRICE_DESC ->
                Comparator.comparing(PublicCatalogServiceImpl::minPrice)
                        .reversed()
                        .thenComparing(byTitle);
        };
    }

    private static BigDecimal minPrice(PublicProduct product) {
        return product.variants().stream()
                .map(PublicVariant::price)
                .min(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
    }
}
