package it.orbita.agenda.event;

import java.time.Instant;
import java.util.UUID;

/** Pubblicato quando il salone rifiuta una prenotazione online entro la finestra di rifiuto. */
public record AppointmentRejected(
        UUID tenantId, UUID appointmentId, UUID customerId, Instant startsAt, String reason) {}
