package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.OrderChannel;

/**
 * Ordine incassato, in euro, al netto di sconti e rimborsi. Gli importi non sono arrotondati: si
 * arrotonda solo il totale mostrato.
 *
 * @param marketplace nome del marketplace, se la vendita arriva da li'
 * @param country paese di consegna; per ritiri e prodotti virtuali quello di fatturazione o l'Italia
 * @param gross totale incassato, IVA compresa
 * @param net lo stesso senza IVA
 * @param accessories spedizione e supplementi, IVA compresa, gia' dentro {@code gross}
 * @param accessoriesNet gli stessi senza IVA
 * @param refunded quanto e' stato rimborsato, IVA compresa
 */
public record SaleData(
        UUID orderId,
        String number,
        Instant paidAt,
        OrderChannel channel,
        @Nullable String marketplace,
        String country,
        BigDecimal gross,
        BigDecimal net,
        BigDecimal accessories,
        BigDecimal accessoriesNet,
        BigDecimal refunded,
        List<Line> lines) {

    /**
     * Riga dell'ordine.
     *
     * @param variantId nullo per le righe libere dei preventivi
     * @param quantity pezzi venduti senza quelli resi
     * @param costQuantity pezzi usciti dal magazzino e non rientrati: anche i resi rovinati sono un costo
     * @param unitCost costo scritto sul preventivo, se c'e'
     */
    public record Line(
            @Nullable UUID variantId,
            String productCode,
            String variantCode,
            String title,
            @Nullable String label,
            int quantity,
            int costQuantity,
            BigDecimal gross,
            BigDecimal net,
            @Nullable BigDecimal unitCost) {}
}
