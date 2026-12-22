package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.ConfirmationStatus;

/**
 * Conferma delle ore di una commessa in un mese.
 *
 * @param status nullo se va chiesta, anche perche' le ore sono cambiate dopo la richiesta
 * @param hours ore approvate adesso
 * @param note cosa non torna al cliente
 * @param link pagina del cliente; nulla se l'indirizzo dell'app non e' configurato
 */
public record HoursConfirmationResponse(
        UUID projectId,
        String project,
        LocalDate month,
        BigDecimal hours,
        @Nullable ConfirmationStatus status,
        @Nullable String contactName,
        @Nullable String contactEmail,
        @Nullable Instant sentAt,
        @Nullable String answeredBy,
        @Nullable String note,
        @Nullable String link) {}
