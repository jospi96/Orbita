package it.orbita.agenda.event;

import java.time.Instant;
import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/** Pubblicato quando il salone rifiuta una prenotazione online entro la finestra di rifiuto. */
@Externalized("orbita.agenda.appointment-rejected::#{tenantId()}")
public record AppointmentRejected(
        UUID tenantId, UUID appointmentId, UUID customerId, Instant startsAt, String reason) {}
