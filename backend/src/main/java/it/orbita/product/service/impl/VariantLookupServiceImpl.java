package it.orbita.product.service.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.product.dao.AttributeValueRepository;
import it.orbita.product.dao.ProductRepository;
import it.orbita.product.dao.ProductSpecifications;
import it.orbita.product.dao.ProductVariantRepository;
import it.orbita.product.dto.VariantPageResponse;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.entity.AttributeValue;
import it.orbita.product.entity.Product;
import it.orbita.product.entity.ProductTranslation;
import it.orbita.product.entity.ProductVariant;
import it.orbita.product.service.CatalogSettingsService;
import it.orbita.product.service.VariantLookupService;
import it.orbita.shared.util.Strings;

/** Varianti con i dati essenziali del prodotto, per magazzino ed e-commerce. */
@Service
@Transactional(readOnly = true)
class VariantLookupServiceImpl implements VariantLookupService {

    private static final int MAX_PAGE_SIZE = 100;
    /** Id che non esiste: evita una clausola {@code in} vuota. */
    private static final UUID NONE = new UUID(0, 0);

    private final ProductVariantRepository variants;
    private final ProductRepository products;
    private final AttributeValueRepository values;
    private final CatalogSettingsService settings;

    VariantLookupServiceImpl(
            ProductVariantRepository variants,
            ProductRepository products,
            AttributeValueRepository values,
            CatalogSettingsService settings) {
        this.variants = variants;
        this.products = products;
        this.values = values;
        this.settings = settings;
    }

    @Override
    public VariantPageResponse search(@Nullable String query, int page, int size) {
        String text = Strings.trimToNull(query);
        PageRequest pageRequest =
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by("code"));
        Page<ProductVariant> found;
        if (text == null) {
            found = variants.search(true, "", List.of(NONE), pageRequest);
        } else {
            List<UUID> productIds = products.findAll(ProductSpecifications.matches(text)).stream()
                    .map(Product::getId)
                    .collect(Collectors.toCollection(ArrayList::new));
            productIds.add(NONE);
            String pattern =
                    "%" + text.toLowerCase(Locale.ROOT).replace("%", "\\%").replace("_", "\\_") + "%";
            found = variants.search(false, pattern, productIds, pageRequest);
        }
        return new VariantPageResponse(
                summaries(found.getContent()), found.getTotalElements(), found.getNumber(), found.getSize());
    }

    @Override
    public List<VariantSummary> find(Collection<UUID> variantIds) {
        if (variantIds.isEmpty()) {
            return List.of();
        }
        List<ProductVariant> found = variants.findAllById(variantIds).stream()
                .sorted(Comparator.comparing(ProductVariant::getCode))
                .toList();
        return summaries(found);
    }

    private List<VariantSummary> summaries(List<ProductVariant> page) {
        if (page.isEmpty()) {
            return List.of();
        }
        Map<UUID, Product> productMap =
                products
                        .findAllById(page.stream()
                                .map(ProductVariant::getProductId)
                                .distinct()
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(Product::getId, Function.identity()));
        Map<UUID, AttributeValue> valueMap = valuesOf(page);
        String language = settings.get().defaultLanguage();
        return page.stream()
                .filter(v -> productMap.containsKey(v.getProductId()))
                .map(v -> summary(v, productMap.get(v.getProductId()), valueMap, language))
                .toList();
    }

    private Map<UUID, AttributeValue> valuesOf(List<ProductVariant> page) {
        List<UUID> ids =
                page.stream().flatMap(v -> v.getValueIds().stream()).distinct().toList();
        return ids.isEmpty()
                ? Map.of()
                : values.findByIdIn(ids).stream().collect(Collectors.toMap(AttributeValue::getId, Function.identity()));
    }

    private static VariantSummary summary(
            ProductVariant variant, Product product, Map<UUID, AttributeValue> valueMap, String language) {
        Map<UUID, Integer> order = new HashMap<>();
        List<UUID> attributeIds = product.getAttributeIds();
        for (int i = 0; i < attributeIds.size(); i++) {
            order.put(attributeIds.get(i), i);
        }
        String label = variant.getValueIds().stream()
                .map(valueMap::get)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingInt(v -> order.getOrDefault(v.getAttributeId(), Integer.MAX_VALUE)))
                .map(AttributeValue::getValue)
                .collect(Collectors.joining(" / "));
        String title = product.translation(language)
                .or(() -> product.getTranslations().stream().findFirst())
                .map(ProductTranslation::getTitle)
                .orElse(product.getCode());
        return new VariantSummary(
                variant.getId(),
                product.getId(),
                product.getCode(),
                product.getType(),
                variant.getCode(),
                title,
                label,
                variant.getBarcode(),
                variant.isActive(),
                product.getStatus(),
                variant.getPrice(),
                Map.copyOf(variant.getFixedPrices()),
                product.getVatRate(),
                product.getBrandId(),
                Set.copyOf(product.getCategoryIds()));
    }
}
