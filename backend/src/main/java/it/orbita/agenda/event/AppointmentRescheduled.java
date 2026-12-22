package it.orbita.agenda.event;

import java.time.Instant;
import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/**
 * Pubblicato quando un appuntamento cambia orario: il cliente va avvisato e i promemoria spostati.
 *
 * @param timeZone fuso orario della sede, per programmare i promemoria all'ora locale
 */
@Externalized("orbita.agenda.appointment-rescheduled::#{tenantId()}")
public record AppointmentRescheduled(
        UUID tenantId,
        UUID appointmentId,
        UUID customerId,
        UUID locationId,
        Instant previousStartsAt,
        Instant startsAt,
        int reconfirmationDaysBefore,
        String timeZone) {}
