package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Ordine com'e' adesso su un marketplace. Quello che il canale non comunica resta nullo: lo aggiunge
 * l'operatore. Importi nella valuta dell'ordine, IVA inclusa.
 *
 * @param paidAt quando ha pagato il cliente; nullo finche' il canale non conferma il pagamento
 * @param ownStock falso se la merce parte dai magazzini del marketplace
 * @param currency nulla se il canale non ha ancora comunicato gli importi
 * @param note messaggio del cliente o altre cose da sapere
 * @param address indirizzo di consegna; le parti mancanti sono vuote, il paese c'e' sempre
 * @param total quanto ha pagato il cliente; nullo se vale la somma di righe e spedizione
 * @param refunded totale rimborsato finora
 */
public record MarketplaceOrder(
        String orderId,
        Instant orderedAt,
        @Nullable Instant paidAt,
        boolean cancelled,
        boolean ownStock,
        @Nullable String currency,
        Buyer buyer,
        @Nullable String note,
        @Nullable AddressDto address,
        List<Line> lines,
        BigDecimal shipping,
        @Nullable BigDecimal total,
        BigDecimal refunded,
        @Nullable Parcel parcel) {

    /** Chi ha comprato. Con la partita IVA l'ordine chiede la fattura. */
    public record Buyer(
            @Nullable String name,
            @Nullable String email,
            @Nullable String phone,
            @Nullable String companyName,
            @Nullable String taxCode,
            @Nullable String vatId) {}

    public record Line(
            String sku,
            String title,
            int quantity,
            @Nullable BigDecimal unitPrice) {}

    /** Spedizione fatta sul canale. */
    public record Parcel(
            Instant shippedAt,
            @Nullable String carrier,
            @Nullable String trackingNumber) {}
}
