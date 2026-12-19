package it.orbita.notification.sender;

import java.util.UUID;

import it.orbita.customer.dto.CustomerContact;
import it.orbita.notification.model.NotificationTemplate;

/** Messaggio pronto per l'invio su un canale. */
public record OutgoingMessage(
        UUID notificationId,
        UUID tenantId,
        NotificationTemplate template,
        UUID appointmentId,
        CustomerContact recipient) {}
