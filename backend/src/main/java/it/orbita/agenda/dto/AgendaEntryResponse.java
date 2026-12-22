package it.orbita.agenda.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.agenda.model.AppointmentStatus;
import it.orbita.agenda.model.BookingChannel;

/**
 * Appuntamento come lo mostra l'agenda dello staff: con nome e telefono del cliente.
 *
 * @param customerBlocked il cliente non puo' piu' prenotare online, per le troppe assenze
 */
public record AgendaEntryResponse(
        UUID id,
        UUID locationId,
        UUID operatorId,
        UUID customerId,
        String customerName,
        @Nullable String customerPhone,
        boolean customerBlocked,
        Instant startsAt,
        Instant endsAt,
        AppointmentStatus status,
        BookingChannel channel,
        @Nullable Instant rejectableUntil,
        boolean forced,
        List<AppointmentLineResponse> lines) {}
