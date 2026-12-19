package it.orbita.agenda.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Competenza, es. "Colore", "Piega". Puo' appartenere a una categoria. */
@Entity
@Table(name = "skill")
public class Skill extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(nullable = false)
    private boolean active = true;

    protected Skill() {}

    public Skill(String name, UUID categoryId) {
        this.name = Strings.requireText(name, "Nome della competenza");
        this.categoryId = categoryId;
    }

    public String getName() {
        return name;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public boolean isActive() {
        return active;
    }
}
