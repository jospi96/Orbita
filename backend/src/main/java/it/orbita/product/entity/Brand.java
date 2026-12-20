package it.orbita.product.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Marchio del produttore. I codici variante sono univoci all'interno di un marchio. */
@Entity
@Table(name = "product_brand")
public class Brand extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    protected Brand() {}

    public Brand(String name) {
        rename(name);
    }

    public String getName() {
        return name;
    }

    public void rename(String name) {
        this.name = Strings.requireText(name, "Nome del marchio");
    }
}
