package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Situazione di una variante per i report di magazzino.
 *
 * @param available pezzi vendibili online; nullo se la giacenza non e' seguita
 * @param averageCost costo medio ponderato in euro, se noto
 * @param firstMovementAt primo movimento: dice da quanto la merce e' in magazzino
 */
public record StockValueRow(
        UUID variantId,
        String code,
        String title,
        String label,
        int onHand,
        @Nullable Integer available,
        @Nullable Integer reorderThreshold,
        @Nullable BigDecimal averageCost,
        @Nullable Instant lastSaleAt,
        @Nullable Instant firstMovementAt) {

    /** Vero alla soglia di riordino o sotto. */
    public boolean lowStock() {
        return reorderThreshold != null && available != null && available <= reorderThreshold;
    }
}
