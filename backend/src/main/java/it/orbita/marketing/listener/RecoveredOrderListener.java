package it.orbita.marketing.listener;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.event.OrderCancelled;
import it.orbita.ecommerce.event.OrderPlaced;
import it.orbita.marketing.service.CartReminderService;

/** Lega gli ordini ai promemoria dei carrelli da cui sono nati. */
@Component
class RecoveredOrderListener {

    private final CartReminderService reminders;

    RecoveredOrderListener(CartReminderService reminders) {
        this.reminders = reminders;
    }

    @ApplicationModuleListener
    void on(OrderPlaced event) {
        reminders.orderPlaced(event);
    }

    @ApplicationModuleListener
    void on(OrderCancelled event) {
        reminders.orderCancelled(event.tenantId(), event.orderId());
    }
}
