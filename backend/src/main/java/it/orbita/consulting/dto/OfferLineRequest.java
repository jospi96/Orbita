package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.WorkUnit;

/**
 * Riga di un'offerta, IVA esclusa.
 *
 * @param employeeId persona proposta; nulla se si offre solo un profilo o un'attivita'
 * @param rate tariffa per unita', o importo se a corpo
 */
public record OfferLineRequest(
        @Nullable UUID employeeId,
        @NotBlank @Size(max = 300) String description,
        @NotNull WorkUnit unit,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal rate,

        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2)
        BigDecimal quantity) {}
