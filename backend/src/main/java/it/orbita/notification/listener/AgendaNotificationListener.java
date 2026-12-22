package it.orbita.notification.listener;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import it.orbita.agenda.event.AppointmentBooked;
import it.orbita.agenda.event.AppointmentCancelled;
import it.orbita.agenda.event.AppointmentRejected;
import it.orbita.agenda.event.AppointmentRescheduled;
import it.orbita.notification.service.NotificationService;

/** Trasforma gli eventi dell'agenda in notifiche programmate (sezione "Notifiche" dell'analisi). */
@Component
class AgendaNotificationListener {

    private final NotificationService notifications;

    AgendaNotificationListener(NotificationService notifications) {
        this.notifications = notifications;
    }

    @ApplicationModuleListener
    void on(AppointmentBooked event) {
        notifications.scheduleForBooking(event);
    }

    @ApplicationModuleListener
    void on(AppointmentRescheduled event) {
        notifications.handleReschedule(event);
    }

    @ApplicationModuleListener
    void on(AppointmentRejected event) {
        notifications.handleRejection(event);
    }

    @ApplicationModuleListener
    void on(AppointmentCancelled event) {
        notifications.handleCancellation(event);
    }
}
