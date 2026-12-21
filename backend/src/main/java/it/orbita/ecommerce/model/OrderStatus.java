package it.orbita.ecommerce.model;

/** Stati base di un ordine del negozio. Gli stati personalizzati dell'azienda arrivano con il back office (E6). */
public enum OrderStatus {
    /** In attesa del pagamento (bonifico o pagamento online non ancora confermato): la merce resta prenotata. */
    PENDING_PAYMENT,
    PAID,
    /** In preparazione; ci arriva subito un ordine con pagamento alla consegna. */
    PROCESSING,
    SHIPPED,
    READY_FOR_PICKUP,
    DELIVERED,
    CANCELLED,
    REFUNDED
}
