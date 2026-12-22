package it.orbita.product.service.impl;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.product.dao.AttributeValueRepository;
import it.orbita.product.dao.BrandRepository;
import it.orbita.product.dao.ProductAttributeRepository;
import it.orbita.product.dao.ProductCategoryRepository;
import it.orbita.product.dao.ProductRepository;
import it.orbita.product.dao.ProductSpecifications;
import it.orbita.product.dao.ProductVariantRepository;
import it.orbita.product.dto.AttributeSelection;
import it.orbita.product.dto.AttributeValueResponse;
import it.orbita.product.dto.CatalogSettingsResponse;
import it.orbita.product.dto.GenerateVariantsRequest;
import it.orbita.product.dto.NewVariantRequest;
import it.orbita.product.dto.ProductPageResponse;
import it.orbita.product.dto.ProductRequest;
import it.orbita.product.dto.ProductResponse;
import it.orbita.product.dto.ProductStatusRequest;
import it.orbita.product.dto.ProductSummaryResponse;
import it.orbita.product.dto.TranslationDto;
import it.orbita.product.dto.VariantRequest;
import it.orbita.product.dto.VariantResponse;
import it.orbita.product.entity.AttributeValue;
import it.orbita.product.entity.Brand;
import it.orbita.product.entity.Product;
import it.orbita.product.entity.ProductAttribute;
import it.orbita.product.entity.ProductTranslation;
import it.orbita.product.entity.ProductVariant;
import it.orbita.product.event.ProductChanged;
import it.orbita.product.exception.ProductErrorCode;
import it.orbita.product.mapper.ProductMapper;
import it.orbita.product.model.ProductStatus;
import it.orbita.product.service.CatalogSettingsService;
import it.orbita.product.service.ProductService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.util.Strings;

/**
 * Prodotti e varianti. Regole principali: codice prodotto univoco per azienda, codice variante
 * univoco per marchio, un valore per ogni attributo del prodotto su ogni variante, traduzione
 * obbligatoria nella lingua predefinita e solo nelle lingue attive.
 */
@Service
@Transactional(readOnly = true)
class ProductServiceImpl implements ProductService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_GENERATED_VARIANTS = 500;

    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final BrandRepository brands;
    private final ProductAttributeRepository attributes;
    private final AttributeValueRepository values;
    private final ProductCategoryRepository categories;
    private final CatalogSettingsService settings;
    private final ActivityLog activities;
    private final ProductMapper mapper;
    private final ApplicationEventPublisher events;

    ProductServiceImpl(
            ProductRepository products,
            ProductVariantRepository variants,
            BrandRepository brands,
            ProductAttributeRepository attributes,
            AttributeValueRepository values,
            ProductCategoryRepository categories,
            CatalogSettingsService settings,
            ProductMapper mapper,
            ActivityLog activities,
            ApplicationEventPublisher events) {
        this.products = products;
        this.variants = variants;
        this.brands = brands;
        this.attributes = attributes;
        this.values = values;
        this.categories = categories;
        this.settings = settings;
        this.mapper = mapper;
        this.activities = activities;
        this.events = events;
    }

    @Override
    public ProductPageResponse search(
            @Nullable String query, @Nullable ProductStatus status, @Nullable UUID categoryId, int page, int size) {
        List<Specification<Product>> filters = new ArrayList<>();
        String text = Strings.trimToNull(query);
        if (text != null) {
            filters.add(ProductSpecifications.matches(text));
        }
        if (status != null) {
            filters.add(ProductSpecifications.hasStatus(status));
        }
        if (categoryId != null) {
            filters.add(ProductSpecifications.inCategory(categoryId));
        }
        PageRequest pageRequest =
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by("code"));
        Page<Product> found = products.findAll(Specification.allOf(filters), pageRequest);
        return new ProductPageResponse(
                summaries(found.getContent()),
                found.getTotalElements(),
                pageRequest.getPageNumber(),
                pageRequest.getPageSize());
    }

    @Override
    public ProductResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Override
    @Transactional
    public ProductResponse create(ProductRequest request) {
        requireUniqueProductCode(request.code(), null);
        requireBrand(request.brandId());
        requireCategories(request.categoryIdsOrEmpty());
        List<ProductTranslation> translations = validatedTranslations(request.translations());
        Product product = new Product(request.code().trim(), request.type(), request.brandId(), request.vatRate());
        product.update(
                request.code().trim(),
                request.type(),
                request.brandId(),
                request.vatRate(),
                request.deliveryExtension());
        product.replaceTranslations(translations);
        product.replaceCategories(request.categoryIdsOrEmpty());
        products.save(product);
        if (request.price() != null) {
            requireUniqueVariantCode(product.getBrandId(), product.getCode(), null);
            ProductVariant variant = new ProductVariant(
                    product.getId(), product.getBrandId(), product.getCode(), request.price(), Set.of());
            variant.update(product.getCode(), request.barcode(), request.price(), true);
            variants.save(variant);
        }
        changed(product, "PRODUCT_CREATED", "Prodotto " + product.getCode() + " creato");
        return toResponse(product);
    }

    @Override
    @Transactional
    public ProductResponse update(UUID id, ProductRequest request) {
        Product product = find(id);
        requireUniqueProductCode(request.code(), id);
        requireBrand(request.brandId());
        requireCategories(request.categoryIdsOrEmpty());
        List<ProductTranslation> translations = validatedTranslations(request.translations());
        if (!Objects.equals(product.getBrandId(), request.brandId())) {
            moveVariantsToBrand(product, request.brandId());
        }
        product.update(
                request.code().trim(),
                request.type(),
                request.brandId(),
                request.vatRate(),
                request.deliveryExtension());
        product.replaceTranslations(translations);
        product.replaceCategories(request.categoryIdsOrEmpty());
        changed(product, "PRODUCT_CHANGED", "Prodotto " + product.getCode() + " modificato");
        return toResponse(product);
    }

    @Override
    @Transactional
    public ProductResponse changeStatus(UUID id, ProductStatusRequest request) {
        Product product = find(id);
        if (request.status() != ProductStatus.DRAFT
                && variants.findByProductIdOrderByCodeAsc(id).stream().noneMatch(ProductVariant::isActive)) {
            throw new BusinessRuleException(
                    ProductErrorCode.NOT_PUBLISHABLE, "Per metterlo in vendita serve almeno una variante attiva");
        }
        product.changeStatus(request.status());
        changed(
                product,
                "PRODUCT_STATUS_CHANGED",
                "Prodotto " + product.getCode() + " " + statusName(request.status()));
        return toResponse(product);
    }

    @Override
    @Transactional
    public ProductResponse generateVariants(UUID productId, GenerateVariantsRequest request) {
        Product product = find(productId);
        List<ProductAttribute> selected = orderedAttributes(request.attributes());
        Map<UUID, List<AttributeValue>> chosen = chosenValues(request.attributes());
        List<ProductVariant> existing = variants.findByProductIdOrderByCodeAsc(productId);
        Set<UUID> selectedIds = selected.stream().map(ProductAttribute::getId).collect(Collectors.toSet());
        boolean hasAttributeVariants =
                existing.stream().anyMatch(v -> !v.getValueIds().isEmpty());
        if (hasAttributeVariants && !selectedIds.equals(Set.copyOf(product.getAttributeIds()))) {
            throw new BusinessRuleException(
                    ProductErrorCode.INVALID_VARIANT_VALUES,
                    "Le varianti esistenti usano altri attributi: scegli gli stessi attributi del prodotto");
        }
        // Un prodotto semplice che diventa a varianti: la variante predefinita resta, disattivata.
        existing.stream()
                .filter(v -> v.getValueIds().isEmpty() && v.isActive())
                .forEach(v -> v.update(v.getCode(), v.getBarcode(), v.getPrice(), false));
        selected.forEach(attribute -> product.addAttribute(attribute.getId()));

        Set<Set<UUID>> present =
                existing.stream().map(ProductVariant::getValueIds).collect(Collectors.toSet());
        List<List<AttributeValue>> combinations = combinations(selected, chosen);
        if (combinations.size() > MAX_GENERATED_VARIANTS) {
            throw new BusinessRuleException(
                    ProductErrorCode.INVALID_VARIANT_VALUES,
                    "Troppe combinazioni (" + combinations.size() + "): al massimo " + MAX_GENERATED_VARIANTS);
        }
        for (List<AttributeValue> combination : combinations) {
            Set<UUID> ids = combination.stream().map(AttributeValue::getId).collect(Collectors.toSet());
            if (present.add(ids)) {
                String code = freeVariantCode(product, generatedCode(product.getCode(), combination));
                variants.save(new ProductVariant(product.getId(), product.getBrandId(), code, request.price(), ids));
            }
        }
        changed(product, "PRODUCT_CHANGED", "Varianti del prodotto " + product.getCode() + " generate");
        return toResponse(product);
    }

    @Override
    @Transactional
    public VariantResponse addVariant(UUID productId, NewVariantRequest request) {
        Product product = find(productId);
        List<ProductVariant> existing = variants.findByProductIdOrderByCodeAsc(productId);
        Set<UUID> valueIds = request.valueIdsOrEmpty();
        List<AttributeValue> chosen = values.findByIdIn(valueIds);
        if (chosen.size() != valueIds.size()) {
            throw new BusinessRuleException(
                    ProductErrorCode.INVALID_VARIANT_VALUES, "Valore dell'attributo inesistente");
        }
        Map<UUID, Long> perAttribute =
                chosen.stream().collect(Collectors.groupingBy(AttributeValue::getAttributeId, Collectors.counting()));
        if (perAttribute.values().stream().anyMatch(count -> count > 1)) {
            throw new BusinessRuleException(
                    ProductErrorCode.INVALID_VARIANT_VALUES, "Una variante ha un solo valore per attributo");
        }
        if (product.getAttributeIds().isEmpty() && !valueIds.isEmpty()) {
            if (!existing.isEmpty()) {
                throw new BusinessRuleException(
                        ProductErrorCode.INVALID_VARIANT_VALUES,
                        "Il prodotto ha gia' varianti senza attributi: usa la generazione delle varianti");
            }
            attributes.findAllById(perAttribute.keySet()).stream()
                    .sorted(Comparator.comparingInt(ProductAttribute::getSortOrder)
                            .thenComparing(ProductAttribute::getName))
                    .forEach(attribute -> product.addAttribute(attribute.getId()));
        } else if (!perAttribute.keySet().equals(Set.copyOf(product.getAttributeIds()))) {
            throw new BusinessRuleException(
                    ProductErrorCode.INVALID_VARIANT_VALUES, "Serve un valore per ogni attributo del prodotto");
        }
        if (existing.stream().anyMatch(v -> v.getValueIds().equals(valueIds))) {
            throw new BusinessRuleException(
                    ProductErrorCode.INVALID_VARIANT_VALUES, "Esiste gia' una variante con questi valori");
        }
        requireUniqueVariantCode(product.getBrandId(), request.code().trim(), null);
        ProductVariant variant = new ProductVariant(
                product.getId(), product.getBrandId(), request.code().trim(), request.price(), valueIds);
        variant.update(request.code().trim(), request.barcode(), request.price(), true);
        variant.setWeightGrams(request.weightGrams());
        variants.save(variant);
        changed(product, "PRODUCT_CHANGED", "Variante " + variant.getCode() + " aggiunta a " + product.getCode());
        return toVariantResponse(variant, valuesById(variant.getValueIds()), attributeOrder(product));
    }

    @Override
    @Transactional
    public VariantResponse updateVariant(UUID productId, UUID variantId, VariantRequest request) {
        Product product = find(productId);
        ProductVariant variant = variants.findById(variantId)
                .filter(v -> v.getProductId().equals(productId))
                .orElseThrow(() -> new ResourceNotFoundException("Variante", variantId));
        requireUniqueVariantCode(variant.getBrandId(), request.code().trim(), variantId);
        variant.update(request.code().trim(), request.barcode(), request.price(), request.active());
        variant.setWeightGrams(request.weightGrams());
        changed(
                product,
                "PRODUCT_CHANGED",
                "Variante " + variant.getCode() + " modificata, prezzo "
                        + variant.getPrice().toPlainString());
        return toVariantResponse(variant, valuesById(variant.getValueIds()), attributeOrder(product));
    }

    // --- regole -------------------------------------------------------------------------------

    /** Annota la modifica e avvisa gli altri moduli (webhook e marketplace). */
    private void changed(Product product, String action, String summary) {
        activities.record(action, summary);
        events.publishEvent(new ProductChanged(TenantContext.require(), product.getId()));
    }

    private Product find(UUID id) {
        return products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Prodotto", id));
    }

    private void requireUniqueProductCode(String code, @Nullable UUID currentId) {
        products.findByCodeIgnoreCase(code.trim())
                .filter(existing -> !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw new BusinessRuleException(
                            ProductErrorCode.DUPLICATE_CODE,
                            "Esiste gia' il prodotto con codice " + existing.getCode());
                });
    }

    private void requireUniqueVariantCode(@Nullable UUID brandId, String code, @Nullable UUID currentId) {
        variants.findByBrandAndCode(brandId, code)
                .filter(existing -> !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw new BusinessRuleException(
                            ProductErrorCode.DUPLICATE_CODE,
                            "Il codice " + existing.getCode()
                                    + " e' gia' usato da un'altra variante dello stesso marchio");
                });
    }

    private void requireBrand(@Nullable UUID brandId) {
        if (brandId != null && !brands.existsById(brandId)) {
            throw new ResourceNotFoundException("Marchio", brandId);
        }
    }

    private void requireCategories(Set<UUID> categoryIds) {
        if (!categoryIds.isEmpty() && categories.findAllById(categoryIds).size() != categoryIds.size()) {
            throw new ResourceNotFoundException("Categoria", categoryIds);
        }
    }

    private List<ProductTranslation> validatedTranslations(List<TranslationDto> translations) {
        CatalogSettingsResponse catalog = settings.get();
        for (TranslationDto translation : translations) {
            if (!catalog.languages().contains(translation.language())) {
                throw new BusinessRuleException(
                        ProductErrorCode.LANGUAGE_NOT_ENABLED,
                        "La lingua " + translation.language() + " non e' attiva nel catalogo");
            }
        }
        if (translations.stream().noneMatch(t -> t.language().equals(catalog.defaultLanguage()))) {
            throw new BusinessRuleException(
                    ProductErrorCode.DEFAULT_TRANSLATION_REQUIRED,
                    "Serve il titolo nella lingua predefinita (" + catalog.defaultLanguage() + ")");
        }
        return translations.stream().map(mapper::toEntity).toList();
    }

    /** Il cambio di marchio sposta tutte le varianti, se nessun codice va in conflitto. */
    private void moveVariantsToBrand(Product product, @Nullable UUID brandId) {
        List<ProductVariant> own = variants.findByProductIdOrderByCodeAsc(product.getId());
        for (ProductVariant variant : own) {
            requireUniqueVariantCode(brandId, variant.getCode(), variant.getId());
        }
        own.forEach(variant -> variant.moveToBrand(brandId));
    }

    private List<ProductAttribute> orderedAttributes(List<AttributeSelection> selections) {
        List<UUID> ids =
                selections.stream().map(AttributeSelection::attributeId).toList();
        if (new HashSet<>(ids).size() != ids.size()) {
            throw new BusinessRuleException(ProductErrorCode.INVALID_VARIANT_VALUES, "Attributo ripetuto");
        }
        Map<UUID, ProductAttribute> found = attributes.findAllById(ids).stream()
                .collect(Collectors.toMap(ProductAttribute::getId, Function.identity()));
        return ids.stream()
                .map(id -> {
                    ProductAttribute attribute = found.get(id);
                    if (attribute == null) {
                        throw new ResourceNotFoundException("Attributo", id);
                    }
                    return attribute;
                })
                .toList();
    }

    private Map<UUID, List<AttributeValue>> chosenValues(List<AttributeSelection> selections) {
        Map<UUID, List<AttributeValue>> chosen = new HashMap<>();
        for (AttributeSelection selection : selections) {
            Set<UUID> ids = new LinkedHashSet<>(selection.valueIds());
            List<AttributeValue> found = values.findByIdIn(ids);
            if (found.size() != ids.size()
                    || found.stream().anyMatch(v -> !v.getAttributeId().equals(selection.attributeId()))) {
                throw new BusinessRuleException(
                        ProductErrorCode.INVALID_VARIANT_VALUES, "Un valore non appartiene al suo attributo");
            }
            chosen.put(
                    selection.attributeId(),
                    found.stream()
                            .sorted(Comparator.comparingInt(AttributeValue::getSortOrder)
                                    .thenComparing(AttributeValue::getValue))
                            .toList());
        }
        return chosen;
    }

    /** Prodotto cartesiano dei valori, nell'ordine degli attributi. */
    private static List<List<AttributeValue>> combinations(
            List<ProductAttribute> ordered, Map<UUID, List<AttributeValue>> chosen) {
        List<List<AttributeValue>> result = List.of(List.of());
        for (ProductAttribute attribute : ordered) {
            List<List<AttributeValue>> next = new ArrayList<>();
            for (List<AttributeValue> partial : result) {
                for (AttributeValue value : chosen.get(attribute.getId())) {
                    List<AttributeValue> extended = new ArrayList<>(partial);
                    extended.add(value);
                    next.add(extended);
                }
            }
            result = next;
        }
        return result;
    }

    /** Codice del prodotto seguito dai valori, es. TSHIRT-M-ROSSO. */
    static String generatedCode(String productCode, List<AttributeValue> combination) {
        StringBuilder code = new StringBuilder(productCode);
        for (AttributeValue value : combination) {
            String part = Normalizer.normalize(value.getValue(), Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "")
                    .toUpperCase(Locale.ROOT)
                    .replaceAll("[^A-Z0-9]+", "");
            if (!part.isEmpty()) {
                code.append('-').append(part);
            }
        }
        return code.length() > 60 ? code.substring(0, 60) : code.toString();
    }

    private String freeVariantCode(Product product, String base) {
        String candidate = base;
        int suffix = 2;
        while (variants.findByBrandAndCode(product.getBrandId(), candidate).isPresent()) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    // --- risposte -----------------------------------------------------------------------------

    private ProductResponse toResponse(Product product) {
        List<ProductVariant> own = variants.findByProductIdOrderByCodeAsc(product.getId());
        Map<UUID, AttributeValue> valueMap =
                valuesById(own.stream().flatMap(v -> v.getValueIds().stream()).collect(Collectors.toSet()));
        Map<UUID, Integer> order = attributeOrder(product);
        String brandName = product.getBrandId() == null
                ? null
                : brands.findById(product.getBrandId()).map(Brand::getName).orElse(null);
        String defaultLanguage = settings.get().defaultLanguage();
        List<TranslationDto> translations = product.getTranslations().stream()
                .map(mapper::toDto)
                .sorted(Comparator.comparing((TranslationDto t) -> !t.language().equals(defaultLanguage))
                        .thenComparing(TranslationDto::language))
                .toList();
        return new ProductResponse(
                product.getId(),
                product.getCode(),
                product.getType(),
                product.getStatus(),
                product.getBrandId(),
                brandName,
                product.getVatRate(),
                product.getDeliveryExtension(),
                List.copyOf(product.getCategoryIds()),
                product.getAttributeIds(),
                translations,
                own.stream().map(v -> toVariantResponse(v, valueMap, order)).toList());
    }

    private VariantResponse toVariantResponse(
            ProductVariant variant, Map<UUID, AttributeValue> valueMap, Map<UUID, Integer> attributeOrder) {
        List<AttributeValueResponse> variantValues = variant.getValueIds().stream()
                .map(valueMap::get)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingInt(
                        v -> attributeOrder.getOrDefault(v.getAttributeId(), Integer.MAX_VALUE)))
                .map(mapper::toResponse)
                .toList();
        return new VariantResponse(
                variant.getId(),
                variant.getProductId(),
                variant.getCode(),
                variant.getBarcode(),
                variant.getPrice(),
                variant.isActive(),
                variant.getWeightGrams(),
                variantValues);
    }

    private Map<UUID, AttributeValue> valuesById(Set<UUID> ids) {
        return ids.isEmpty()
                ? Map.of()
                : values.findByIdIn(ids).stream().collect(Collectors.toMap(AttributeValue::getId, Function.identity()));
    }

    private static Map<UUID, Integer> attributeOrder(Product product) {
        Map<UUID, Integer> order = new HashMap<>();
        List<UUID> ids = product.getAttributeIds();
        for (int i = 0; i < ids.size(); i++) {
            order.put(ids.get(i), i);
        }
        return order;
    }

    private List<ProductSummaryResponse> summaries(List<Product> page) {
        if (page.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<ProductVariant>> byProduct =
                variants.findByProductIdIn(page.stream().map(Product::getId).toList()).stream()
                        .collect(Collectors.groupingBy(ProductVariant::getProductId));
        Set<UUID> brandIds =
                page.stream().map(Product::getBrandId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, String> brandNames =
                brands.findAllById(brandIds).stream().collect(Collectors.toMap(Brand::getId, Brand::getName));
        String defaultLanguage = settings.get().defaultLanguage();
        return page.stream()
                .map(product -> {
                    List<ProductVariant> own = byProduct.getOrDefault(product.getId(), List.of());
                    List<BigDecimal> prices = own.stream()
                            .filter(ProductVariant::isActive)
                            .map(ProductVariant::getPrice)
                            .toList();
                    String title = product.translation(defaultLanguage)
                            .or(() -> product.getTranslations().stream().findFirst())
                            .map(ProductTranslation::getTitle)
                            .orElse(product.getCode());
                    return new ProductSummaryResponse(
                            product.getId(),
                            product.getCode(),
                            title,
                            product.getType(),
                            product.getStatus(),
                            product.getBrandId() == null ? null : brandNames.get(product.getBrandId()),
                            own.size(),
                            prices.stream().min(Comparator.naturalOrder()).orElse(null),
                            prices.stream().max(Comparator.naturalOrder()).orElse(null));
                })
                .toList();
    }

    private static String statusName(ProductStatus status) {
        return switch (status) {
            case DRAFT -> "tolto dalla vendita";
            case LOCAL -> "in vendita solo in negozio";
            case PUBLISHED -> "pubblicato online";
        };
    }
}
