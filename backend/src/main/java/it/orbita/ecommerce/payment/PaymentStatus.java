package it.orbita.ecommerce.payment;

/** Stato di un pagamento online letto dal provider. */
public enum PaymentStatus {
    /** Incassato: l'ordine diventa pagato. */
    PAID,
    /** Non ancora concluso (es. 3D Secure in corso): si aspetta. */
    PENDING,
    /** Rifiutato o annullato dal cliente: il cliente puo' riprovare finche' l'ordine non scade. */
    FAILED
}
