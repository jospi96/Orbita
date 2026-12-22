package it.orbita.ecommerce.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import it.orbita.ecommerce.model.OrderStatus;

/** Voce dello storico di un ordine, visibile solo al back office. */
@Embeddable
public class OrderHistoryEntry {

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status;

    @Column(nullable = false, length = 1000)
    private String description;

    protected OrderHistoryEntry() {}

    public OrderHistoryEntry(Instant occurredAt, OrderStatus status, String description) {
        this.occurredAt = occurredAt;
        this.status = status;
        this.description = description;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getDescription() {
        return description;
    }
}
