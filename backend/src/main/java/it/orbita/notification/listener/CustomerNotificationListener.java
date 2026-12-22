package it.orbita.notification.listener;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import it.orbita.customer.event.CustomerMessageRequested;
import it.orbita.notification.service.NotificationService;

/** Mette in coda le email dell'area cliente: account e assistenza. */
@Component
class CustomerNotificationListener {

    private final NotificationService notifications;

    CustomerNotificationListener(NotificationService notifications) {
        this.notifications = notifications;
    }

    @ApplicationModuleListener
    void on(CustomerMessageRequested event) {
        notifications.queueCustomerMessage(event);
    }
}
