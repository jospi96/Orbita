package it.orbita.consulting.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Commessa da scrivere.
 *
 * @param managerId responsabile, una persona di Gestione personale
 * @param purchaseOrder numero d'ordine del cliente
 * @param confirmHours il cliente conferma le ore prima della fattura
 */
public record ProjectRequest(
        @NotNull UUID clientId,
        @Nullable UUID managerId,
        @NotBlank @Size(max = 200) String title,
        @Nullable @Size(max = 100) String purchaseOrder,
        @Nullable LocalDate startsOn,
        @Nullable LocalDate endsOn,
        @Nullable @Size(max = 2000) String notes,
        @NotNull Boolean confirmHours,
        @NotNull @Size(max = 200) List<@Valid ProjectLineRequest> lines) {}
