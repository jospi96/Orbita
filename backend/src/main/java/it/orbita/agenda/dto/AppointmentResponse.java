package it.orbita.agenda.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.agenda.model.AppointmentStatus;
import it.orbita.agenda.model.BookingChannel;

public record AppointmentResponse(
        UUID id,
        UUID customerId,
        UUID locationId,
        UUID operatorId,
        Instant startsAt,
        Instant endsAt,
        AppointmentStatus status,
        BookingChannel channel,
        @Nullable Instant rejectableUntil,
        @Nullable String rejectionReason,
        boolean forced,
        List<AppointmentLineResponse> lines) {}
