package it.orbita.notification.sender;

/** Invio fallito su un canale: la notifica viene segnata come FAILED. */
public class NotificationDeliveryException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public NotificationDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
