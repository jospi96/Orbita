package it.orbita.agenda.event;

import java.time.Instant;
import java.util.UUID;

/** Pubblicato alla disdetta: libera lo slot e attiva la lista d'attesa. */
public record AppointmentCancelled(
        UUID tenantId,
        UUID appointmentId,
        UUID customerId,
        UUID locationId,
        Instant startsAt,
        Instant endsAt,
        boolean byCustomer) {}
