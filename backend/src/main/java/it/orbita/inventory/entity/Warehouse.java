package it.orbita.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/**
 * Magazzino dell'azienda. Solo quelli attivi con {@code sellOnline} contano per la disponibilita'
 * del negozio; la priorita' (piu' bassa = prima) decide da dove si preleva.
 */
@Entity
@Table(name = "inventory_warehouse")
public class Warehouse extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 300)
    private @Nullable String address;

    @Column(name = "sell_online", nullable = false)
    private boolean sellOnline;

    @Column(nullable = false)
    private int priority;

    @Column(nullable = false)
    private boolean active = true;

    protected Warehouse() {}

    public Warehouse(String name, @Nullable String address, boolean sellOnline, int priority) {
        update(name, address, sellOnline, priority, true);
    }

    public String getName() {
        return name;
    }

    public @Nullable String getAddress() {
        return address;
    }

    public boolean isSellOnline() {
        return sellOnline;
    }

    public int getPriority() {
        return priority;
    }

    public boolean isActive() {
        return active;
    }

    /** Vero se la sua merce si puo' vendere nel negozio online. */
    public boolean isOnline() {
        return active && sellOnline;
    }

    public void update(String name, @Nullable String address, boolean sellOnline, int priority, boolean active) {
        this.name = Strings.requireText(name, "Nome del magazzino");
        this.address = Strings.trimToNull(address);
        this.sellOnline = sellOnline;
        this.priority = priority;
        this.active = active;
    }
}
