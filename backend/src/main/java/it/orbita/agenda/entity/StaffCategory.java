package it.orbita.agenda.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Categoria operatore, es. "Parrucchiere donna". Configurabile dall'admin. */
@Entity
@Table(name = "staff_category")
public class StaffCategory extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean active = true;

    protected StaffCategory() {}

    public StaffCategory(String name, int sortOrder) {
        this.name = Strings.requireText(name, "Nome della categoria");
        this.sortOrder = sortOrder;
    }

    public String getName() {
        return name;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isActive() {
        return active;
    }
}
