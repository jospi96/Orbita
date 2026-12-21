package it.orbita.ecommerce.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;

/** Impostazioni del negozio comuni a tutte le insegne dell'azienda; per ora il contatore degli ordini. */
@Entity
@Table(name = "shop_settings")
public class ShopSettings extends TenantScopedEntity {

    @Column(name = "order_counter", nullable = false)
    private long orderCounter;

    /** Numero del prossimo ordine (W-00001...): la versione dell'entita' evita doppioni concorrenti. */
    public String nextOrderNumber() {
        orderCounter++;
        return "W-%05d".formatted(orderCounter);
    }
}
