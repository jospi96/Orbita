package it.orbita.payroll.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Dati dell'azienda da scrivere sui cedolini e mese da cui sono ufficiali. */
public record PayrollSettingsDto(
        @Nullable LocalDate officialFrom,
        @Nullable @Size(max = 200) String companyName,
        @Nullable @Size(max = 30) String companyTaxCode,
        @Nullable @Size(max = 300) String companyAddress,
        @Nullable @Size(max = 50) String inpsNumber,
        @Nullable @Size(max = 50) String inailNumber,
        @Nullable @Size(max = 100) String inailAuthorization) {}
