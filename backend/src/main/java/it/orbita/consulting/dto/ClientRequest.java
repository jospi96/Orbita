package it.orbita.consulting.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Azienda cliente. Partita IVA e indirizzo si possono completare dopo: servono per la fattura.
 *
 * @param paymentDays giorni entro cui paga
 * @param endOfMonth i giorni si contano dalla fine del mese della fattura
 * @param vat IVA delle fatture; nulla = quella delle impostazioni
 */
public record ClientRequest(
        @NotBlank @Size(max = 200) String name,
        @Nullable @Size(max = 30) String vatId,
        @Nullable @Size(max = 20) String taxCode,
        @Nullable @Pattern(regexp = "[A-Za-z0-9]{7}") String sdiCode,
        @Nullable @Email @Size(max = 200) String pec,
        @Nullable @Size(max = 300) String line,
        @Nullable @Size(max = 20) String postalCode,
        @Nullable @Size(max = 100) String city,
        @Nullable @Size(max = 50) String province,
        @NotNull @Pattern(regexp = "[A-Z]{2}") String country,
        @NotNull @Min(0) @Max(365) Integer paymentDays,
        @NotNull Boolean endOfMonth,
        @Nullable @Valid ServiceVatDto vat,
        @Nullable @Size(max = 2000) String notes,
        @NotNull Boolean active,
        @NotNull @Size(max = 50) List<@Valid ClientContactDto> contacts) {}
