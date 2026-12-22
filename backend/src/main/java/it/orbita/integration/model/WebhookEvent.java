package it.orbita.integration.model;

/** Fatti che un webhook puo' raccontare a un altro programma. */
public enum WebhookEvent {
    ORDER_PLACED("order.placed"),
    ORDER_PAID("order.paid"),
    ORDER_SHIPPED("order.shipped"),
    ORDER_CANCELLED("order.cancelled"),
    ORDER_REFUNDED("order.refunded"),
    PRODUCT_CHANGED("product.changed"),
    STOCK_CHANGED("stock.changed"),
    /** Messaggio di prova, mandato solo a richiesta. */
    PING("ping");

    private final String type;

    WebhookEvent(String type) {
        this.type = type;
    }

    /** Nome scritto nel messaggio: fa parte del contratto e non va cambiato. */
    public String type() {
        return type;
    }
}
