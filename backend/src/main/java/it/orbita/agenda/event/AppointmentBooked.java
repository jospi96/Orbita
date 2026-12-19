package it.orbita.agenda.event;

import java.time.Instant;
import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/**
 * Pubblicato quando un appuntamento viene creato (da qualsiasi canale).
 *
 * @param timeZone fuso orario della sede, per programmare i promemoria all'ora locale
 */
@Externalized("orbita.agenda.appointment-booked::#{tenantId()}")
public record AppointmentBooked(
        UUID tenantId,
        UUID appointmentId,
        UUID customerId,
        UUID locationId,
        UUID operatorId,
        Instant startsAt,
        Instant rejectableUntil,
        String channel,
        int reconfirmationDaysBefore,
        String timeZone) {}
