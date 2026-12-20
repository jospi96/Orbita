package it.orbita.product.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Attributo definito dall'azienda da cui nascono le varianti, es. "Taglia" o "Colore". */
@Entity
@Table(name = "product_attribute")
public class ProductAttribute extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected ProductAttribute() {}

    public ProductAttribute(String name, int sortOrder) {
        update(name, sortOrder);
    }

    public String getName() {
        return name;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void update(String name, int sortOrder) {
        this.name = Strings.requireText(name, "Nome dell'attributo");
        this.sortOrder = sortOrder;
    }
}
