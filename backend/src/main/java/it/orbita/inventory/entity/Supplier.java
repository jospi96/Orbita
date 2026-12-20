package it.orbita.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Fornitore della merce. */
@Entity
@Table(name = "inventory_supplier")
public class Supplier extends TenantScopedEntity {

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 200)
    private @Nullable String email;

    @Column(length = 50)
    private @Nullable String phone;

    @Column(name = "vat_number", length = 30)
    private @Nullable String vatNumber;

    @Column(length = 1000)
    private @Nullable String notes;

    @Column(nullable = false)
    private boolean active = true;

    protected Supplier() {}

    public Supplier(String name) {
        this.name = Strings.requireText(name, "Nome del fornitore");
    }

    public String getName() {
        return name;
    }

    public @Nullable String getEmail() {
        return email;
    }

    public @Nullable String getPhone() {
        return phone;
    }

    public @Nullable String getVatNumber() {
        return vatNumber;
    }

    public @Nullable String getNotes() {
        return notes;
    }

    public boolean isActive() {
        return active;
    }

    public void update(
            String name,
            @Nullable String email,
            @Nullable String phone,
            @Nullable String vatNumber,
            @Nullable String notes,
            boolean active) {
        this.name = Strings.requireText(name, "Nome del fornitore");
        this.email = Strings.trimToNull(email);
        this.phone = Strings.trimToNull(phone);
        this.vatNumber = Strings.trimToNull(vatNumber);
        this.notes = Strings.trimToNull(notes);
        this.active = active;
    }
}
