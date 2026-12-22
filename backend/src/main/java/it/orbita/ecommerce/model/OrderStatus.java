package it.orbita.ecommerce.model;

/** Stati base di un ordine del negozio. Quelli dell'azienda ne precisano uno (vedi CustomOrderStatus). */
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
    REFUNDED;

    /** Vero finche' la merce e' ancora dell'azienda: solo allora l'ordine si puo' annullare. */
    public boolean isBeforeShipping() {
        return this == PENDING_PAYMENT || this == PAID || this == PROCESSING || this == READY_FOR_PICKUP;
    }
}
