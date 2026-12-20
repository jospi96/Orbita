package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Variante da riordinare.
 *
 * @param available pezzi liberi in tutti i magazzini attivi
 * @param incoming pezzi gia' ordinati ai fornitori e non ancora arrivati
 * @param dailySales media delle vendite al giorno nel periodo impostato
 * @param coverageDays giorni che la giacenza libera copre a questo ritmo; nullo senza vendite
 * @param suggested quantita' suggerita: copertura dei giorni di consegna piu' la scorta, meno
 *     giacenza e merce in arrivo
 */
public record ReorderRow(
        UUID variantId,
        String variantCode,
        String title,
        String label,
        @Nullable UUID supplierId,
        @Nullable String supplierName,
        @Nullable String supplierCode,
        @Nullable BigDecimal purchasePrice,
        int leadTimeDays,
        int available,
        int incoming,
        BigDecimal dailySales,
        @Nullable Integer coverageDays,
        @Nullable Integer reorderThreshold,
        int suggested) {}
