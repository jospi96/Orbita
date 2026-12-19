package it.orbita.notification.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import it.orbita.notification.service.NotificationService;

/** Invia periodicamente le notifiche scadute ({@code orbita.notifications.dispatch-delay}). */
@Component
class NotificationDispatchJob {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatchJob.class);

    private final NotificationService notifications;

    NotificationDispatchJob(NotificationService notifications) {
        this.notifications = notifications;
    }

    @Scheduled(fixedDelayString = "${orbita.notifications.dispatch-delay:PT1M}")
    void run() {
        int processed = notifications.dispatchDue();
        if (processed > 0) {
            log.debug("Elaborate {} notifiche", processed);
        }
    }
}
