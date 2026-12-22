package it.orbita.notification.listener;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import it.orbita.ecommerce.event.ShopMessageRequested;
import it.orbita.notification.service.NotificationService;

/** Mette in coda gli avvisi scritti dal negozio online: ordini, resi e account dei clienti. */
@Component
class ShopNotificationListener {

    private final NotificationService notifications;

    ShopNotificationListener(NotificationService notifications) {
        this.notifications = notifications;
    }

    @ApplicationModuleListener
    void on(ShopMessageRequested event) {
        notifications.queueShopMessage(event);
    }
}
