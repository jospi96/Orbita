package it.orbita.payroll.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.model.PensionBase;
import it.orbita.payroll.model.PensionPeriod;

/**
 * Fondo pensione dell'azienda; le percentuali sono quelle proposte a chi si iscrive.
 *
 * @param registerNumber numero dell'albo COVIP
 * @param dueDay giorno del mese dopo il periodo entro cui versare
 * @param referencePattern causale del bonifico, con {cf}, {azienda}, {anno} e {periodo}
 */
public record PensionFundRequest(
        @NotBlank @Size(max = 150) String name,
        @Nullable @Size(max = 20) String registerNumber,

        @Nullable @Pattern(regexp = "[A-Z]{2}[0-9]{2}[A-Z0-9]{10,30}", message = "IBAN non valido")
        String iban,

        @NotNull PensionBase base,

        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 3)
        BigDecimal employeePercent,

        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 3)
        BigDecimal companyPercent,

        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 3)
        BigDecimal severancePercent,

        @NotNull PensionPeriod period,
        @NotNull @Min(1) @Max(28) Integer dueDay,
        @Nullable @Size(max = 140) String referencePattern,
        @Nullable @Size(max = 1000) String notes) {}
