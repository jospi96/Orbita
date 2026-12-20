package it.orbita.product.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

    public void update(String name, @Nullable UUID parentId, int sortOrder) {
        if (parentId != null && parentId.equals(getId())) {
            throw new IllegalArgumentException("Una categoria non puo' essere figlia di se stessa");
        }
        this.name = Strings.requireText(name, "Nome della categoria");
        this.parentId = parentId;
        this.sortOrder = sortOrder;
    }
}
