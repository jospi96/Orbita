package it.orbita.product.entity;

import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Valore di un attributo, es. "M" per "Taglia". */
@Entity
@Table(name = "product_attribute_value")
public class AttributeValue extends TenantScopedEntity {

    @Column(name = "attribute_id", nullable = false, updatable = false)
    private UUID attributeId;

    @Column(name = "value_text", nullable = false, length = 100)
    private String value;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected AttributeValue() {}

    public AttributeValue(UUID attributeId, String value, int sortOrder) {
        this.attributeId = Objects.requireNonNull(attributeId, "attributeId");
        update(value, sortOrder);
    }

    public UUID getAttributeId() {
        return attributeId;
    }

    public String getValue() {
        return value;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void update(String value, int sortOrder) {
        this.value = Strings.requireText(value, "Valore dell'attributo");
        this.sortOrder = sortOrder;
    }
}
