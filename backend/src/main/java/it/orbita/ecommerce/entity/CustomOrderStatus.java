package it.orbita.ecommerce.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/**
 * Stato aggiunto dall'azienda. Precisa uno stato base, che continua a decidere cosa si puo' fare
 * con l'ordine: un ordine puo' averlo solo mentre si trova in quello stato base.
 */
@Entity
@Table(name = "shop_order_status")
public class CustomOrderStatus extends TenantScopedEntity {

    @Column(nullable = false, length = 60)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "base_status", nullable = false, length = 30)
    private OrderStatus baseStatus;

    @Column(length = 7)
    private @Nullable String color;

    /** Se falso il cliente vede solo lo stato base. */
    @Column(name = "visible_to_customer", nullable = false)
    private boolean visibleToCustomer;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean active;

    protected CustomOrderStatus() {}

    public CustomOrderStatus(String name, OrderStatus baseStatus) {
        this.name = Strings.requireText(name, "Nome dello stato");
        this.baseStatus = baseStatus;
    }

    public void update(String name, @Nullable String color, boolean visibleToCustomer, int position, boolean active) {
        this.name = Strings.requireText(name, "Nome dello stato");
        this.color = color;
        this.visibleToCustomer = visibleToCustomer;
        this.position = position;
        this.active = active;
    }

    public String getName() {
        return name;
    }

    public OrderStatus getBaseStatus() {
        return baseStatus;
    }

    public @Nullable String getColor() {
        return color;
    }

    public boolean isVisibleToCustomer() {
        return visibleToCustomer;
    }

    public int getPosition() {
        return position;
    }

    public boolean isActive() {
        return active;
    }
}
