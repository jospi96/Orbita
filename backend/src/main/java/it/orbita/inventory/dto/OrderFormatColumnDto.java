package it.orbita.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import it.orbita.inventory.model.OrderExportField;

/** Colonna del file d'ordine: quale campo e con che intestazione. */
public record OrderFormatColumnDto(
        @NotNull OrderExportField field,
        @NotBlank @Size(max = 60) String header) {}
