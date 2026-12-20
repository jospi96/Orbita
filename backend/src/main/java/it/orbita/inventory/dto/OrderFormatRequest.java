package it.orbita.inventory.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Formato del file d'ordine per un fornitore: colonne nell'ordine voluto, separatore ({@code ;},
 * {@code ,}, {@code |} o tabulazione), virgola decimale e riga d'intestazione.
 */
public record OrderFormatRequest(
        @NotNull @Pattern(regexp = "[;,|\\t]") String separator,
        boolean decimalComma,
        boolean includeHeader,
        @NotEmpty @Size(max = 20) List<@Valid OrderFormatColumnDto> columns) {}
