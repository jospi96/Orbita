package it.crm.agenda;

import java.time.Instant;
import java.util.UUID;

/** Pubblicato quando un appuntamento viene creato (da qualsiasi canale). */
public record AppointmentBooked(UUID tenantId, UUID appointmentId, UUID customerId, UUID operatorId,
        Instant startsAt, Instant rejectableUntil, String channel, int reconfirmationDaysBefore) {
}
