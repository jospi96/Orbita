package it.orbita.product.entity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.product.model.ProductStatus;
import it.orbita.product.model.ProductType;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/**
 * Prodotto del catalogo. Prezzo, codice e giacenza stanno sulle varianti: anche un prodotto senza
 * attributi ha una variante, quella predefinita.
 */
@Entity
@Table(name = "product")
public class Product extends TenantScopedEntity {

    /** L'aliquota piu' alta in Europa e' il 27%: oltre e' quasi certo un errore di battitura. */
    private static final BigDecimal MAX_VAT = new BigDecimal("30");

    @Column(nullable = false, length = 64)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductStatus status = ProductStatus.DRAFT;

    @Column(name = "brand_id")
    private @Nullable UUID brandId;

    /** Aliquota IVA in percentuale, es. 22.00. I prezzi delle varianti sono IVA inclusa. */
    @Column(name = "vat_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal vatRate;

    /** Estensione che consegna il prodotto virtuale (file, licenza...); nulla per i fisici. */
    @Column(name = "delivery_extension", length = 100)
    private @Nullable String deliveryExtension;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "product_translation", joinColumns = @JoinColumn(name = "product_id"))
    private Set<ProductTranslation> translations = new LinkedHashSet<>();

    /** Attributi da cui sono generate le varianti, nell'ordine scelto. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "product_attribute_link", joinColumns = @JoinColumn(name = "product_id"))
    @OrderColumn(name = "position")
    @Column(name = "attribute_id", nullable = false)
    private List<UUID> attributeIds = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "product_category_link", joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "category_id", nullable = false)
    private Set<UUID> categoryIds = new LinkedHashSet<>();

    protected Product() {}

    public Product(String code, ProductType type, @Nullable UUID brandId, BigDecimal vatRate) {
        this.code = Strings.requireText(code, "Codice del prodotto");
        this.type = Objects.requireNonNull(type, "type");
        this.brandId = brandId;
        setVatRate(vatRate);
    }

    public String getCode() {
        return code;
    }

    public ProductType getType() {
        return type;
    }

    public ProductStatus getStatus() {
        return status;
    }

    public @Nullable UUID getBrandId() {
        return brandId;
    }

    public BigDecimal getVatRate() {
        return vatRate;
    }

    public @Nullable String getDeliveryExtension() {
        return deliveryExtension;
    }

    public Set<ProductTranslation> getTranslations() {
        return Set.copyOf(translations);
    }

    public Optional<ProductTranslation> translation(String language) {
        return translations.stream()
                .filter(t -> t.getLanguage().equals(language))
                .findFirst();
    }

    public List<UUID> getAttributeIds() {
        return List.copyOf(attributeIds);
    }

    public Set<UUID> getCategoryIds() {
        return Set.copyOf(categoryIds);
    }

    public void update(
            String code,
            ProductType type,
            @Nullable UUID brandId,
            BigDecimal vatRate,
            @Nullable String deliveryExtension) {
        this.code = Strings.requireText(code, "Codice del prodotto");
        this.type = Objects.requireNonNull(type, "type");
        this.brandId = brandId;
        this.deliveryExtension = type == ProductType.VIRTUAL ? Strings.trimToNull(deliveryExtension) : null;
        setVatRate(vatRate);
    }

    /** Sostituisce le traduzioni: una sola per lingua. */
    public void replaceTranslations(List<ProductTranslation> translations) {
        Set<String> languages = new HashSet<>();
        for (ProductTranslation translation : translations) {
            if (!languages.add(translation.getLanguage())) {
                throw new DomainValidationException("Due traduzioni per la lingua " + translation.getLanguage());
            }
        }
        this.translations.clear();
        this.translations.addAll(translations);
    }

    /** Aggiunge o sostituisce la traduzione di una lingua, lasciando le altre. */
    public void putTranslation(ProductTranslation translation) {
        translations.removeIf(t -> t.getLanguage().equals(translation.getLanguage()));
        translations.add(translation);
    }

    public void replaceCategories(Set<UUID> categoryIds) {
        this.categoryIds.clear();
        this.categoryIds.addAll(categoryIds);
    }

    public void addAttribute(UUID attributeId) {
        if (!attributeIds.contains(attributeId)) {
            attributeIds.add(attributeId);
        }
    }

    public void changeStatus(ProductStatus status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    private void setVatRate(BigDecimal vatRate) {
        Objects.requireNonNull(vatRate, "vatRate");
        if (vatRate.signum() < 0 || vatRate.compareTo(MAX_VAT) > 0) {
            throw new DomainValidationException("Aliquota IVA non valida, il massimo e' 30%: " + vatRate);
        }
        this.vatRate = vatRate;
    }
}
