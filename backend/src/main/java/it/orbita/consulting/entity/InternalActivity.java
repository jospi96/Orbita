package it.orbita.consulting.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Lavoro che non si fattura a nessuno: formazione, riunioni interne, attesa. */
@Entity
@Table(name = "consulting_activity")
public class InternalActivity extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private boolean active = true;

    protected InternalActivity() {}

    public InternalActivity(String name) {
        update(name, true);
    }

    public final void update(String newName, boolean newActive) {
        name = Strings.requireText(newName, "Nome dell'attivita'");
        active = newActive;
    }

    public String getName() {
        return name;
    }

    public boolean isActive() {
        return active;
    }
}
