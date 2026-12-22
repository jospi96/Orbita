package it.orbita.ecommerce.dto;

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

import it.orbita.ecommerce.model.QuotePaymentMode;

/** Preventivo scritto dall'operatore; {@code validUntil} e' l'ultimo giorno in cui il cliente puo' comprare. */
public record QuoteRequest(
        @NotNull UUID storefrontId,
        @NotBlank @Size(max = 2) String language,
        @NotBlank @Size(max = 3) String currency,
        @NotBlank @Email @Size(max = 200) String email,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Nullable @Size(max = 50) String phone,
        @NotNull LocalDate validUntil,
        @NotNull QuotePaymentMode paymentMode,
        @Nullable @Size(max = 2000) String customerMessage,
        @Nullable @Size(max = 2000) String internalNote,
        @NotEmpty @Size(max = 200) List<@Valid QuoteLineRequest> lines) {}
