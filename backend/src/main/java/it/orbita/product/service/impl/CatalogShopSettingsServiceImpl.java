package it.orbita.product.service.impl;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.product.dao.ProductCategoryRepository;
import it.orbita.product.dao.ProductVariantRepository;
import it.orbita.product.entity.ProductCategory;
import it.orbita.product.entity.ProductVariant;
import it.orbita.product.exception.ProductErrorCode;
import it.orbita.product.service.CatalogSettingsService;
import it.orbita.product.service.CatalogShopSettingsService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
class CatalogShopSettingsServiceImpl implements CatalogShopSettingsService {

    private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");

    private final ProductVariantRepository variants;
    private final ProductCategoryRepository categories;
    private final CatalogSettingsService settings;

    CatalogShopSettingsServiceImpl(
            ProductVariantRepository variants, ProductCategoryRepository categories, CatalogSettingsService settings) {
        this.variants = variants;
        this.categories = categories;
        this.settings = settings;
    }

    @Override
    public Map<String, BigDecimal> fixedPrices(UUID variantId) {
        return new LinkedHashMap<>(findVariant(variantId).getFixedPrices());
    }

    @Override
    @Transactional
    public Map<String, BigDecimal> replaceFixedPrices(UUID variantId, Map<String, BigDecimal> prices) {
        prices.keySet().forEach(currency -> {
            if (!CURRENCY.matcher(currency).matches()) {
                throw new BusinessRuleException(
                        ProductErrorCode.INVALID_VARIANT_VALUES, "Valuta non valida: " + currency);
            }
        });
        ProductVariant variant = findVariant(variantId);
        variant.replaceFixedPrices(prices);
        return new LinkedHashMap<>(variant.getFixedPrices());
    }

    @Override
    public Map<String, String> categoryNames(UUID categoryId) {
        return new LinkedHashMap<>(findCategory(categoryId).getTranslations());
    }

    @Override
    @Transactional
    public Map<String, String> replaceCategoryNames(UUID categoryId, Map<String, String> names) {
        var enabled = settings.get().languages();
        names.keySet().forEach(language -> {
            if (!enabled.contains(language)) {
                throw new BusinessRuleException(
                        ProductErrorCode.LANGUAGE_NOT_ENABLED, "Lingua non attiva nel catalogo: " + language);
            }
        });
        ProductCategory category = findCategory(categoryId);
        category.replaceTranslations(names);
        return new LinkedHashMap<>(category.getTranslations());
    }

    private ProductVariant findVariant(UUID id) {
        return variants.findById(id).orElseThrow(() -> new ResourceNotFoundException("Variante", id));
    }

    private ProductCategory findCategory(UUID id) {
        return categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Categoria", id));
    }
}
