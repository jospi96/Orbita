package it.orbita.inventory.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Disponibilita' online di una variante, per vetrina e checkout.
 *
 * @param available pezzi vendibili subito; nullo se illimitati
 */
public record Availability(
        UUID variantId,
        boolean trackStock,
        boolean allowBackorder,
        @Nullable Integer available) {

    /** Vero se si possono vendere {@code quantity} pezzi, anche sotto zero quando e' ammesso. */
    public boolean canSell(int quantity) {
        return available == null || allowBackorder || available >= quantity;
    }
}
