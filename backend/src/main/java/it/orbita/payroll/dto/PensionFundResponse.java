package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.model.PensionBase;
import it.orbita.payroll.model.PensionPeriod;

/** Fondo pensione dell'azienda. */
public record PensionFundResponse(
        UUID id,
        String name,
        @Nullable String registerNumber,
        @Nullable String iban,
        PensionBase base,
        BigDecimal employeePercent,
        BigDecimal companyPercent,
        BigDecimal severancePercent,
        PensionPeriod period,
        int dueDay,
        @Nullable String referencePattern,
        @Nullable String notes) {}
