package it.orbita.integration.model;

/** Esito dell'invio di un webhook. */
public enum DeliveryStatus {
    PENDING,
    DELIVERED,
    /** Tentativi finiti: si puo' rimandare a mano. */
    FAILED
}
