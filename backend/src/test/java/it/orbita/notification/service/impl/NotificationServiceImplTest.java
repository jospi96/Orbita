package it.orbita.notification.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import it.orbita.agenda.event.AppointmentBooked;
import it.orbita.agenda.event.AppointmentCancelled;
import it.orbita.agenda.event.AppointmentRescheduled;
import it.orbita.customer.dto.CustomerContact;
import it.orbita.customer.model.ContactChannel;
import it.orbita.customer.service.CustomerService;
import it.orbita.ecommerce.event.ShopMessageRequested;
import it.orbita.notification.config.NotificationProperties;
import it.orbita.notification.dao.NotificationRepository;
import it.orbita.notification.entity.Notification;
import it.orbita.notification.model.NotificationStatus;
import it.orbita.notification.model.NotificationTemplate;
import it.orbita.notification.sender.NotificationSender;
import it.orbita.notification.sender.OutgoingMessage;
import it.orbita.platform.dto.PlatformSettingsResponse;
import it.orbita.platform.service.PlatformSettingsService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    /** Lunedi' 11 gennaio 2027, 08:00 ora di Roma. */
    private static final Instant NOW = Instant.parse("2027-01-11T07:00:00Z");

    @Mock
    NotificationRepository notifications;

    @Mock
    CustomerService customers;

    private final NotificationSender email = mock(NotificationSender.class);
    private final PlatformSettingsService platformSettings = mock(PlatformSettingsService.class);
    private final UUID tenantId = UUID.randomUUID();
    private final UUID customerId = UUID.randomUUID();
    private final AppointmentTextServiceImpl texts = mock(AppointmentTextServiceImpl.class);
    private NotificationServiceImpl service;

    @BeforeEach
    void setUp() {
        when(email.channel()).thenReturn(ContactChannel.EMAIL);
        lenient()
                .when(platformSettings.get())
                .thenReturn(new PlatformSettingsResponse(true, true, true, false, 120, 180, 24, 2));
        service = new NotificationServiceImpl(
                notifications,
                customers,
                List.of(email),
                new NotificationProperties(Duration.ofMinutes(1), LocalTime.of(8, 0)),
                texts,
                platformSettings,
                Clock.fixed(NOW, ZoneOffset.UTC));
        lenient()
                .when(customers.getContact(customerId))
                .thenReturn(new CustomerContact(
                        customerId,
                        "Giulia",
                        "Rossi",
                        "+393331234567",
                        "giulia@example.com",
                        ContactChannel.TELEGRAM,
                        null,
                        false));
        lenient()
                .when(texts.write(any(), any(), any(), any()))
                .thenReturn(new AppointmentTextServiceImpl.Text("Oggetto", "Testo"));
    }

    @Test
    void bookingFarAheadSchedulesConfirmationReconfirmationAndDayReminder() {
        var startsAt = Instant.parse("2027-01-20T14:00:00Z");

        service.scheduleForBooking(booked(startsAt));

        var saved = ArgumentCaptor.forClass(Notification.class);
        verify(notifications, atLeastOnce()).save(saved.capture());
        assertThat(saved.getAllValues())
                .extracting(Notification::getTemplate, Notification::getChannel, Notification::getScheduledAt)
                .containsExactly(
                        tuple(NotificationTemplate.BOOKING_CONFIRMED, ContactChannel.EMAIL, NOW),
                        tuple(
                                NotificationTemplate.RECONFIRMATION_REQUEST,
                                ContactChannel.EMAIL,
                                Instant.parse("2027-01-18T14:00:00Z")),
                        tuple(
                                NotificationTemplate.DAY_REMINDER,
                                ContactChannel.TELEGRAM,
                                Instant.parse("2027-01-20T07:00:00Z")));
    }

    @Test
    void bookingForTodaySkipsRemindersInThePast() {
        service.scheduleForBooking(booked(NOW.plus(Duration.ofHours(4))));

        var saved = ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(saved.capture());
        assertThat(saved.getValue().getTemplate()).isEqualTo(NotificationTemplate.BOOKING_CONFIRMED);
    }

    @Test
    void cancellationCancelsPendingRemindersAndNotifiesTheCustomer() {
        var appointmentId = UUID.randomUUID();
        var pending = new Notification(
                tenantId,
                customerId,
                appointmentId,
                ContactChannel.EMAIL,
                NotificationTemplate.DAY_REMINDER,
                NOW.plus(Duration.ofDays(1)));
        when(notifications.findByAppointmentIdAndStatus(appointmentId, NotificationStatus.PENDING))
                .thenReturn(List.of(pending));

        service.handleCancellation(new AppointmentCancelled(
                tenantId,
                appointmentId,
                customerId,
                UUID.randomUUID(),
                NOW.plus(Duration.ofDays(1)),
                NOW.plus(Duration.ofDays(1)).plusSeconds(1800),
                true));

        assertThat(pending.getStatus()).isEqualTo(NotificationStatus.CANCELLED);
        var saved = ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(saved.capture());
        assertThat(saved.getValue().getTemplate()).isEqualTo(NotificationTemplate.APPOINTMENT_CANCELLED);
    }

    @Test
    void dispatchMarksSentFailedOrMissingChannel() {
        var ok = notification(ContactChannel.EMAIL);
        var broken = notification(ContactChannel.EMAIL);
        var noSender = notification(ContactChannel.WHATSAPP);
        when(notifications.findTop100ByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
                        NotificationStatus.PENDING, NOW))
                .thenReturn(List.of(ok, broken, noSender));
        doThrow(new IllegalStateException("SMTP giu'")).doNothing().when(email).send(any());

        int processed = service.dispatchDue();

        assertThat(processed).isEqualTo(3);
        assertThat(ok.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(broken.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(noSender.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(noSender.getError()).contains("WHATSAPP");
    }

    @Test
    void shopMessagesAreQueuedOnTheReachableChannelsAndSentWithTheirText() {
        service.queueShopMessage(new ShopMessageRequested(
                tenantId,
                UUID.randomUUID(),
                "Anna",
                "anna@example.com",
                null,
                Set.of(ContactChannel.EMAIL, ContactChannel.WHATSAPP, ContactChannel.SMS),
                "Ordine W-00001",
                "Ciao Anna"));

        // Senza telefono resta solo l'email.
        var saved = ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(saved.capture());
        Notification queued = saved.getValue();
        assertThat(queued.getChannel()).isEqualTo(ContactChannel.EMAIL);
        assertThat(queued.getTenantId()).isEqualTo(tenantId);

        when(notifications.findTop100ByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
                        NotificationStatus.PENDING, NOW))
                .thenReturn(List.of(queued));
        service.dispatchDue();
        var sent = ArgumentCaptor.forClass(OutgoingMessage.class);
        verify(email).send(sent.capture());
        assertThat(sent.getValue().recipient().email()).isEqualTo("anna@example.com");
        assertThat(sent.getValue().body()).isEqualTo("Ciao Anna");
    }

    private Notification notification(ContactChannel channel) {
        return new Notification(
                tenantId, customerId, UUID.randomUUID(), channel, NotificationTemplate.DAY_REMINDER, NOW);
    }

    private AppointmentBooked booked(Instant startsAt) {
        return new AppointmentBooked(
                tenantId,
                UUID.randomUUID(),
                customerId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                startsAt,
                null,
                "WEB",
                2,
                "Europe/Rome");
    }

    @Test
    void reschedulingMovesTheRemindersAndTellsTheCustomer() {
        var appointmentId = UUID.randomUUID();
        var old = new Notification(
                tenantId, customerId, appointmentId, ContactChannel.EMAIL, NotificationTemplate.DAY_REMINDER, NOW);
        when(notifications.findByAppointmentIdAndStatus(appointmentId, NotificationStatus.PENDING))
                .thenReturn(List.of(old));

        service.handleReschedule(new AppointmentRescheduled(
                tenantId,
                appointmentId,
                customerId,
                UUID.randomUUID(),
                Instant.parse("2027-01-20T14:00:00Z"),
                Instant.parse("2027-01-26T14:00:00Z"),
                2,
                "Europe/Rome"));

        assertThat(old.getStatus()).isEqualTo(NotificationStatus.CANCELLED);
        var saved = ArgumentCaptor.forClass(Notification.class);
        verify(notifications, atLeastOnce()).save(saved.capture());
        assertThat(saved.getAllValues())
                .extracting(Notification::getTemplate, Notification::getScheduledAt)
                .containsExactly(
                        tuple(NotificationTemplate.APPOINTMENT_RESCHEDULED, NOW),
                        tuple(NotificationTemplate.RECONFIRMATION_REQUEST, Instant.parse("2027-01-24T14:00:00Z")),
                        tuple(NotificationTemplate.DAY_REMINDER, Instant.parse("2027-01-26T07:00:00Z")));
    }

    @Test
    void appointmentMessagesAreSentWithTheirText() {
        when(notifications.findTop100ByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
                        NotificationStatus.PENDING, NOW))
                .thenReturn(List.of(notification(ContactChannel.EMAIL)));

        service.dispatchDue();

        var sent = ArgumentCaptor.forClass(OutgoingMessage.class);
        verify(email).send(sent.capture());
        assertThat(sent.getValue().subject()).isEqualTo("Oggetto");
        assertThat(sent.getValue().body()).isEqualTo("Testo");
    }
}
