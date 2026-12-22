package it.orbita.billing.listener;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import it.orbita.billing.service.SaleRegistrationService;
import it.orbita.ecommerce.event.OrderPaid;
import it.orbita.ecommerce.event.OrderRefunded;

/** Trasforma incassi e rimborsi del negozio online in documenti fiscali. */
@Component
class ShopBillingListener {

    private final SaleRegistrationService sales;

    ShopBillingListener(SaleRegistrationService sales) {
        this.sales = sales;
    }

    @ApplicationModuleListener
    void on(OrderPaid event) {
        sales.orderPaid(event.tenantId(), event.orderId(), event.number());
    }

    @ApplicationModuleListener
    void on(OrderRefunded event) {
        sales.orderRefunded(event.tenantId(), event.orderId(), event.number(), event.refundId());
    }
}
