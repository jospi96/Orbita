package it.orbita.agenda.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import it.orbita.agenda.model.BookingChannel;

/**
 * Richiesta di prenotazione.
 *
 * @param force solo per lo staff: inserisce l'appuntamento anche fuori dalle regole (RF-22)
 */
public record BookAppointmentRequest(
        @NotNull UUID customerId,
        @NotNull UUID locationId,
        @NotNull UUID operatorId,
        @NotNull Instant startsAt,
        @NotEmpty List<@NotNull UUID> serviceIds,
        @NotNull BookingChannel channel,
        boolean force) {

    public BookAppointmentRequest {
        serviceIds = serviceIds == null ? null : List.copyOf(serviceIds);
    }
}
