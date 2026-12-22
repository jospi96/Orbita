package it.orbita.billing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Dati fiscali dell'azienda, con la sede in Italia. */
public record SellerDto(
        @NotBlank @Size(max = 80) String name,
        @NotBlank @Size(max = 20) String vatId,
        @Nullable @Size(max = 20) String taxCode,
        @NotNull @Pattern(regexp = "RF(0[1-9]|1[0-9]|20)") String regime,
        @NotBlank @Size(max = 60) String line,
        @NotNull @Pattern(regexp = "\\d{5}") String postalCode,
        @NotBlank @Size(max = 60) String city,
        @NotNull @Pattern(regexp = "[A-Z]{2}") String province,
        @Nullable @Pattern(regexp = "[A-Z]{2}") String reaOffice,
        @Nullable @Size(max = 20) String reaNumber) {}
