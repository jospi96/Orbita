package it.crm.notification;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import it.crm.customer.ContactChannel;
import it.crm.customer.CustomerService;

/** Invia ogni minuto le notifiche scadute. */
@Component
class NotificationDispatcher {

    private final NotificationRepository notifications;
    private final CustomerService customers;
    private final Map<ContactChannel, NotificationSender> senders;
    private final Clock clock;

    NotificationDispatcher(NotificationRepository notifications, CustomerService customers,
            List<NotificationSender> senders, Clock clock) {
        this.notifications = notifications;
        this.customers = customers;
        this.senders = senders.stream().collect(Collectors.toMap(NotificationSender::channel, Function.identity()));
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${crm.notifications.dispatch-delay:PT1M}")
    @Transactional
    void dispatchDue() {
        var now = clock.instant();
        for (Notification n : notifications.findTop100ByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
                Notification.Status.PENDING, now)) {
            NotificationSender sender = senders.get(n.getChannel());
            if (sender == null) {
                n.markFailed("Nessun sender configurato per " + n.getChannel());
                continue;
            }
            try {
                sender.send(n, customers.get(n.getCustomerId()));
                n.markSent(now);
            } catch (RuntimeException ex) {
                n.markFailed(ex.getMessage());
            }
        }
    }
}
