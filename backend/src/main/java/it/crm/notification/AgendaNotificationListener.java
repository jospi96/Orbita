package it.crm.notification;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import it.crm.agenda.AppointmentBooked;
import it.crm.agenda.AppointmentCancelled;
import it.crm.agenda.AppointmentRejected;
import it.crm.customer.ContactChannel;
import it.crm.customer.Customer;
import it.crm.customer.CustomerService;

/** Trasforma gli eventi dell'agenda in notifiche programmate (sezione "Notifiche" dell'analisi). */
@Component
class AgendaNotificationListener {

    // TODO: orario e fuso configurabili per tenant/sede
    private static final LocalTime DAY_REMINDER_TIME = LocalTime.of(8, 0);
    private static final ZoneId ZONE = ZoneId.of("Europe/Rome");

    private final NotificationRepository notifications;
    private final CustomerService customers;
    private final Clock clock;

    AgendaNotificationListener(NotificationRepository notifications, CustomerService customers, Clock clock) {
        this.notifications = notifications;
        this.customers = customers;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(AppointmentBooked e) {
        Customer customer = customers.get(e.customerId());
        var now = clock.instant();
        schedule(e.tenantId(), customer, e.appointmentId(), ContactChannel.EMAIL, NotificationTemplate.BOOKING_CONFIRMED, now);

        var reconfirmAt = e.startsAt().minus(Duration.ofDays(e.reconfirmationDaysBefore()));
        if (reconfirmAt.isAfter(now)) {
            schedule(e.tenantId(), customer, e.appointmentId(), ContactChannel.EMAIL,
                    NotificationTemplate.RECONFIRMATION_REQUEST, reconfirmAt);
        }
        var reminderAt = e.startsAt().atZone(ZONE).toLocalDate().atTime(DAY_REMINDER_TIME).atZone(ZONE).toInstant();
        if (reminderAt.isAfter(now) && reminderAt.isBefore(e.startsAt())) {
            schedule(e.tenantId(), customer, e.appointmentId(), customer.getPreferredChannel(),
                    NotificationTemplate.DAY_REMINDER, reminderAt);
        }
    }

    @ApplicationModuleListener
    void on(AppointmentRejected e) {
        cancelPending(e.appointmentId());
        Customer customer = customers.get(e.customerId());
        schedule(e.tenantId(), customer, e.appointmentId(), customer.getPreferredChannel(),
                NotificationTemplate.BOOKING_REJECTED, clock.instant());
    }

    @ApplicationModuleListener
    void on(AppointmentCancelled e) {
        cancelPending(e.appointmentId());
        Customer customer = customers.get(e.customerId());
        schedule(e.tenantId(), customer, e.appointmentId(), customer.getPreferredChannel(),
                NotificationTemplate.APPOINTMENT_CANCELLED, clock.instant());
    }

    private void schedule(UUID tenantId, Customer customer, UUID appointmentId, ContactChannel channel,
            NotificationTemplate template, java.time.Instant at) {
        notifications.save(new Notification(tenantId, customer.getId(), appointmentId, channel, template, at));
    }

    private void cancelPending(UUID appointmentId) {
        notifications.findByAppointmentIdAndStatus(appointmentId, Notification.Status.PENDING)
                .forEach(Notification::cancel);
    }
}
