package it.orbita.consulting.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Fattura da emettere.
 *
 * @param month mese della proposta
 * @param lines chiavi delle righe scelte
 * @param subject causale
 */
public record ClientInvoiceRequest(
        @NotNull UUID clientId,
        @NotNull LocalDate month,
        @NotEmpty @Size(max = 500) List<@NotBlank @Size(max = 60) String> lines,
        @NotBlank @Size(max = 200) String subject) {}
