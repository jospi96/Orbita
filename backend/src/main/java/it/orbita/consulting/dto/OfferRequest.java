package it.orbita.consulting.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Offerta da scrivere.
 *
 * @param managerId chi segue l'offerta e sara' responsabile della commessa
 * @param message testo per il cliente, nell'email e nel PDF
 * @param terms condizioni in fondo all'offerta
 * @param internalNote nota che il cliente non vede
 */
public record OfferRequest(
        @NotNull UUID clientId,
        @Nullable UUID managerId,
        @NotBlank @Size(max = 150) String contactName,
        @NotBlank @Email @Size(max = 254) String contactEmail,
        @NotBlank @Size(max = 200) String title,
        @Nullable LocalDate startsOn,
        @Nullable LocalDate endsOn,
        @NotNull LocalDate validUntil,
        @Nullable @Size(max = 2000) String message,
        @Nullable @Size(max = 4000) String terms,
        @Nullable @Size(max = 2000) String internalNote,
        @NotEmpty @Size(max = 100) List<@Valid OfferLineRequest> lines) {}
