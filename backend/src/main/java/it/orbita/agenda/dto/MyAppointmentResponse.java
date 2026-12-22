package it.orbita.agenda.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.agenda.model.AppointmentStatus;

/**
 * Appuntamento nell'area del cliente.
 *
 * @param timeZone fuso della sede, in cui mostrare gli orari
 * @param cancellableUntil fino a quando il cliente puo' disdirlo da solo; nullo se non puo' (piu')
 */
public record MyAppointmentResponse(
        UUID id,
        Instant startsAt,
        Instant endsAt,
        AppointmentStatus status,
        String locationName,
        String timeZone,
        String operatorName,
        List<String> services,
        @Nullable Instant cancellableUntil) {}
