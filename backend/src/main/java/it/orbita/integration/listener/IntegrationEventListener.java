package it.orbita.integration.listener;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.event.OrderCancelled;
import it.orbita.ecommerce.event.OrderPaid;
import it.orbita.ecommerce.event.OrderPlaced;
import it.orbita.ecommerce.event.OrderRefunded;
import it.orbita.ecommerce.event.OrderShipped;
import it.orbita.integration.model.WebhookEvent;
import it.orbita.integration.service.WebhookDispatchService;
import it.orbita.inventory.event.StockChanged;
import it.orbita.product.event.ProductChanged;

/** Racconta ai webhook quello che succede a ordini, prodotti e giacenze. */
@Component
class IntegrationEventListener {

    private final WebhookDispatchService webhooks;

    IntegrationEventListener(WebhookDispatchService webhooks) {
        this.webhooks = webhooks;
    }

    @ApplicationModuleListener
    void on(OrderPlaced event) {
        webhooks.orderChanged(event.tenantId(), WebhookEvent.ORDER_PLACED, event.orderId());
    }

    @ApplicationModuleListener
    void on(OrderPaid event) {
        webhooks.orderChanged(event.tenantId(), WebhookEvent.ORDER_PAID, event.orderId());
    }

    @ApplicationModuleListener
    void on(OrderShipped event) {
        webhooks.orderChanged(event.tenantId(), WebhookEvent.ORDER_SHIPPED, event.orderId());
    }

    @ApplicationModuleListener
    void on(OrderCancelled event) {
        webhooks.orderChanged(event.tenantId(), WebhookEvent.ORDER_CANCELLED, event.orderId());
    }

    @ApplicationModuleListener
    void on(OrderRefunded event) {
        webhooks.orderChanged(event.tenantId(), WebhookEvent.ORDER_REFUNDED, event.orderId());
    }

    @ApplicationModuleListener
    void on(ProductChanged event) {
        webhooks.productChanged(event.tenantId(), event.productId());
    }

    @ApplicationModuleListener
    void on(StockChanged event) {
        webhooks.stockChanged(event.tenantId(), event.variantId());
    }
}
