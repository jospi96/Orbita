package it.orbita.agenda.dto;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** Sposta un appuntamento. Con {@code force} lo staff autorizzato ignora disponibilita' e competenze. */
public record RescheduleAppointmentRequest(
        @NotNull UUID operatorId, @NotNull Instant startsAt, boolean force) {}
