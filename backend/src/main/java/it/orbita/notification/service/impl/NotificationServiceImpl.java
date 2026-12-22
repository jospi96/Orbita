package it.orbita.notification.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.agenda.event.AppointmentBooked;
import it.orbita.agenda.event.AppointmentCancelled;
import it.orbita.agenda.event.AppointmentRejected;
import it.orbita.agenda.event.AppointmentRescheduled;
import it.orbita.customer.dto.CustomerContact;
import it.orbita.customer.event.CustomerMessageRequested;
import it.orbita.customer.model.ContactChannel;
import it.orbita.customer.service.CustomerService;
import it.orbita.ecommerce.event.ShopMessageRequested;
import it.orbita.notification.config.NotificationProperties;
import it.orbita.notification.dao.NotificationRepository;
import it.orbita.notification.entity.Attachment;
import it.orbita.notification.entity.Notification;
import it.orbita.notification.model.NotificationStatus;
import it.orbita.notification.model.NotificationTemplate;
import it.orbita.notification.sender.NotificationSender;
import it.orbita.notification.sender.OutgoingMessage;
import it.orbita.notification.service.NotificationService;
import it.orbita.platform.dto.PlatformSettingsResponse;
import it.orbita.platform.service.PlatformSettingsService;

/** Programma le notifiche dagli eventi delle prenotazioni e le invia sui canali attivi. */
@Service
@Transactional
class NotificationServiceImpl implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private final NotificationRepository notifications;
    private final CustomerService customers;
    private final Map<ContactChannel, NotificationSender> senders;
    private final NotificationProperties properties;
    private final AppointmentTextServiceImpl appointmentTexts;
    private final PlatformSettingsService platformSettings;
    private final Clock clock;

    NotificationServiceImpl(
            NotificationRepository notifications,
            CustomerService customers,
            List<NotificationSender> senders,
            NotificationProperties properties,
            AppointmentTextServiceImpl appointmentTexts,
            PlatformSettingsService platformSettings,
            Clock clock) {
        this.notifications = notifications;
        this.customers = customers;
        this.senders = senders.stream().collect(Collectors.toMap(NotificationSender::channel, Function.identity()));
        this.properties = properties;
        this.appointmentTexts = appointmentTexts;
        this.platformSettings = platformSettings;
        this.clock = clock;
    }

    @Override
    public void scheduleForBooking(AppointmentBooked event) {
        CustomerContact customer = customers.getContact(event.customerId());
        Instant now = clock.instant();
        schedule(
                event.tenantId(),
                customer.id(),
                event.appointmentId(),
                ContactChannel.EMAIL,
                NotificationTemplate.BOOKING_CONFIRMED,
                now);
        scheduleReminders(
                new Visit(
                        event.tenantId(),
                        event.appointmentId(),
                        event.startsAt(),
                        event.reconfirmationDaysBefore(),
                        event.timeZone()),
                customer);
    }

    @Override
    public void handleReschedule(AppointmentRescheduled event) {
        cancelPending(event.appointmentId());
        notifyNow(
                event.tenantId(),
                event.customerId(),
                event.appointmentId(),
                NotificationTemplate.APPOINTMENT_RESCHEDULED);
        scheduleReminders(
                new Visit(
                        event.tenantId(),
                        event.appointmentId(),
                        event.startsAt(),
                        event.reconfirmationDaysBefore(),
                        event.timeZone()),
                customers.getContact(event.customerId()));
    }

    /** Dati di un appuntamento che servono a programmare i promemoria. */
    private record Visit(
            UUID tenantId, UUID appointmentId, Instant startsAt, int reconfirmationDaysBefore, String timeZone) {}

    private void scheduleReminders(Visit visit, CustomerContact customer) {
        Instant now = clock.instant();
        Instant reconfirmAt = visit.startsAt().minus(Duration.ofDays(visit.reconfirmationDaysBefore()));
        if (reconfirmAt.isAfter(now)) {
            schedule(
                    visit.tenantId(),
                    customer.id(),
                    visit.appointmentId(),
                    ContactChannel.EMAIL,
                    NotificationTemplate.RECONFIRMATION_REQUEST,
                    reconfirmAt);
        }

        ZoneId zone = ZoneId.of(visit.timeZone());
        Instant reminderAt = visit.startsAt()
                .atZone(zone)
                .toLocalDate()
                .atTime(properties.dayReminderTime())
                .atZone(zone)
                .toInstant();
        if (reminderAt.isAfter(now) && reminderAt.isBefore(visit.startsAt())) {
            schedule(
                    visit.tenantId(),
                    customer.id(),
                    visit.appointmentId(),
                    customer.preferredChannel(),
                    NotificationTemplate.DAY_REMINDER,
                    reminderAt);
        }
    }

    @Override
    public void handleRejection(AppointmentRejected event) {
        cancelPending(event.appointmentId());
        notifyNow(event.tenantId(), event.customerId(), event.appointmentId(), NotificationTemplate.BOOKING_REJECTED);
    }

    @Override
    public void handleCancellation(AppointmentCancelled event) {
        cancelPending(event.appointmentId());
        notifyNow(
                event.tenantId(),
                event.customerId(),
                event.appointmentId(),
                NotificationTemplate.APPOINTMENT_CANCELLED);
    }

    @Override
    public void queueShopMessage(ShopMessageRequested event) {
        Notification.Recipient recipient =
                new Notification.Recipient(event.recipientName(), event.email(), event.phone());
        for (ContactChannel channel : event.channels()) {
            boolean reachable = channel == ContactChannel.EMAIL ? event.email() != null : event.phone() != null;
            if (reachable && channelEnabled(channel)) {
                notifications.save(Notification.direct(
                        event.tenantId(),
                        event.referenceId(),
                        channel,
                        recipient,
                        event.subject(),
                        event.body(),
                        clock.instant()));
            }
        }
    }

    @Override
    public void queueCustomerMessage(CustomerMessageRequested event) {
        if (channelEnabled(ContactChannel.EMAIL)) {
            notifications.save(Notification.direct(
                    event.tenantId(),
                    event.referenceId(),
                    ContactChannel.EMAIL,
                    new Notification.Recipient(event.recipientName(), event.email(), null),
                    event.subject(),
                    event.body(),
                    clock.instant()));
        }
    }

    @Override
    public int dispatchDue() {
        Instant now = clock.instant();
        List<Notification> due = notifications.findTop100ByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
                NotificationStatus.PENDING, now);
        due.forEach(notification -> dispatch(notification, now));
        return due.size();
    }

    private void dispatch(Notification notification, Instant now) {
        if (!channelEnabled(notification.getChannel())) {
            notification.markFailed("Canale " + notification.getChannel() + " disattivato nei parametri globali");
            return;
        }
        NotificationSender sender = senders.get(notification.getChannel());
        if (sender == null) {
            notification.markFailed("Nessun sender configurato per " + notification.getChannel());
            return;
        }
        try {
            OutgoingMessage.Recipient recipient = recipient(notification);
            if (notification.getChannel() == ContactChannel.EMAIL && recipient.email() == null) {
                notification.markFailed("Il cliente non ha un indirizzo email");
                return;
            }
            String subject = notification.getSubject();
            String body = notification.getBody();
            if (body == null && notification.getAppointmentId() != null) {
                var text = appointmentTexts.write(
                        notification.getTemplate(),
                        notification.getTenantId(),
                        notification.getAppointmentId(),
                        recipient.name());
                subject = text.subject();
                body = text.body();
            }
            sender.send(new OutgoingMessage(
                    notification.getId(),
                    notification.getTenantId(),
                    notification.getTemplate(),
                    notification.getAppointmentId(),
                    recipient,
                    subject,
                    body,
                    attachment(notification),
                    html(notification)));
            notification.markSent(now);
        } catch (RuntimeException ex) {
            log.warn("Invio della notifica {} fallito", notification.getId(), ex);
            notification.markFailed(ex.getMessage());
        }
    }

    private static OutgoingMessage.@Nullable File attachment(Notification notification) {
        Attachment attachment = notification.getAttachment();
        return attachment == null
                ? null
                : new OutgoingMessage.File(attachment.getName(), attachment.getMediaType(), attachment.getContent());
    }

    private static OutgoingMessage.@Nullable Html html(Notification notification) {
        String content = notification.getHtml();
        return content == null ? null : new OutgoingMessage.Html(content, notification.getUnsubscribeUrl());
    }

    private OutgoingMessage.Recipient recipient(Notification notification) {
        if (notification.getCustomerId() == null) {
            Notification.Recipient direct = notification.getRecipient();
            return new OutgoingMessage.Recipient(direct.name(), direct.email(), direct.phone());
        }
        CustomerContact contact = customers.getContact(notification.getCustomerId());
        return new OutgoingMessage.Recipient(
                contact.firstName() + " " + contact.lastName(), contact.email(), contact.phone());
    }

    private boolean channelEnabled(ContactChannel channel) {
        PlatformSettingsResponse settings = platformSettings.get();
        return switch (channel) {
            case EMAIL -> settings.emailEnabled();
            case TELEGRAM -> settings.telegramEnabled();
            case WHATSAPP -> settings.whatsappEnabled();
            case SMS -> settings.smsEnabled();
        };
    }

    private void notifyNow(UUID tenantId, UUID customerId, UUID appointmentId, NotificationTemplate template) {
        CustomerContact customer = customers.getContact(customerId);
        schedule(tenantId, customerId, appointmentId, customer.preferredChannel(), template, clock.instant());
    }

    private void schedule(
            UUID tenantId,
            UUID customerId,
            UUID appointmentId,
            ContactChannel channel,
            NotificationTemplate template,
            Instant at) {
        notifications.save(new Notification(tenantId, customerId, appointmentId, channel, template, at));
    }

    private void cancelPending(UUID appointmentId) {
        notifications
                .findByAppointmentIdAndStatus(appointmentId, NotificationStatus.PENDING)
                .forEach(Notification::cancel);
    }
}
