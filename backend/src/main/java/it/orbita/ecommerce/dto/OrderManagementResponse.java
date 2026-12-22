package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Ordine visto dal back office, con quello che ci si puo' fare.
 *
 * @param refundable quanto si puo' ancora rimborsare, nella valuta dell'ordine
 * @param automaticRefund se il rimborso passa dal provider del pagamento; altrimenti si fa a mano
 * @param awaitingCollection se manca ancora l'incasso
 * @param customStatuses stati dell'azienda che valgono per lo stato attuale
 * @param gaps dati mancanti, solo per gli ordini dei marketplace
 */
public record OrderManagementResponse(
        OrderResponse order,
        BigDecimal refundable,
        boolean automaticRefund,
        boolean awaitingCollection,
        @Nullable UUID customStatusId,
        List<CustomOrderStatusDto> customStatuses,
        List<OrderHistoryResponse> history,
        List<OrderRefundResponse> refunds,
        List<ShopReturnResponse> returns,
        List<OrderSerialResponse> serials,
        @Nullable OrderGapsResponse gaps) {}
