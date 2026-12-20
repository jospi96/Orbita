package it.orbita.product.entity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Categoria del catalogo; {@code parentId} nullo per le categorie di primo livello. */
@Entity
@Table(name = "product_category")
public class ProductCategory extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "parent_id")
    private @Nullable UUID parentId;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    /** Nome della categoria nelle altre lingue; senza traduzione vale {@link #name}. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "product_category_translation", joinColumns = @JoinColumn(name = "category_id"))
    @MapKeyColumn(name = "language", length = 2)
    @Column(name = "name", nullable = false, length = 100)
    private Map<String, String> translations = new LinkedHashMap<>();

    protected ProductCategory() {}

    public ProductCategory(String name, @Nullable UUID parentId, int sortOrder) {
        update(name, parentId, sortOrder);
    }

    public String getName() {
        return name;
    }

    public @Nullable UUID getParentId() {
        return parentId;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public Map<String, String> getTranslations() {
        return Map.copyOf(translations);
    }

    public void replaceTranslations(Map<String, String> names) {
        translations.clear();
        names.forEach((language, translated) -> translations.put(language, Strings.requireText(translated, "Nome")));
    }

    public String nameIn(String language) {
        return translations.getOrDefault(language, name);
    }

    public void update(String name, @Nullable UUID parentId, int sortOrder) {
        if (parentId != null && parentId.equals(getId())) {
            throw new IllegalArgumentException("Una categoria non puo' essere figlia di se stessa");
        }
        this.name = Strings.requireText(name, "Nome della categoria");
        this.parentId = parentId;
        this.sortOrder = sortOrder;
    }
}
