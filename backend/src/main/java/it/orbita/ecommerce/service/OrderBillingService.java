package it.orbita.ecommerce.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import it.orbita.ecommerce.dto.OrderBillingData;
import it.orbita.ecommerce.dto.RefundBillingData;

/** Dati degli ordini per la fatturazione. */
public interface OrderBillingService {

    OrderBillingData order(UUID orderId);

    /** Ordine cercato per numero, es. {@code W-00012}. */
    Optional<OrderBillingData> findByNumber(String number);

    RefundBillingData refund(UUID refundId);

    /** Rimborsi dell'ordine, dal primo. */
    List<RefundBillingData> refunds(UUID orderId);

    /** Avvisa il cliente che fattura o nota di credito e' pronta nella pagina dell'ordine. */
    void announceDocument(UUID orderId, boolean creditNote, String documentNumber);
}
