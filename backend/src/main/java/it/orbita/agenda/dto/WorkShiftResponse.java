package it.orbita.agenda.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

public record WorkShiftResponse(
        UUID id, UUID operatorId, UUID locationId, DayOfWeek dayOfWeek, LocalTime startsAt, LocalTime endsAt) {}
