package it.orbita.ecommerce.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.exception.DomainValidationException;

/** Pezzi di una riga d'ordine che il cliente rende. */
@Embeddable
public class ReturnLine {

    /** Posizione della riga nell'ordine, da zero. */
    @Column(name = "order_line", nullable = false)
    private int orderLine;

    @Column(name = "variant_id")
    private @Nullable UUID variantId;

    @Column(nullable = false)
    private int quantity;

    /** Pezzi rimessi in magazzino al rientro; quelli rovinati restano fuori. */
    @Column(name = "restock_quantity", nullable = false)
    private int restockQuantity;

    protected ReturnLine() {}

    public ReturnLine(int orderLine, @Nullable UUID variantId, int quantity) {
        this.orderLine = orderLine;
        this.variantId = variantId;
        this.quantity = quantity;
    }

    void restock(int pieces) {
        if (pieces < 0 || pieces > quantity) {
            throw new DomainValidationException("I pezzi da rimettere in magazzino vanno da 0 a " + quantity);
        }
        this.restockQuantity = pieces;
    }

    public int getOrderLine() {
        return orderLine;
    }

    public @Nullable UUID getVariantId() {
        return variantId;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getRestockQuantity() {
        return restockQuantity;
    }
}
