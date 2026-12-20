package it.orbita.inventory.dto;

import java.util.List;
import java.util.UUID;

/** Formato del file d'ordine; {@code custom} e' falso finche' il fornitore usa quello predefinito. */
public record OrderFormatResponse(
        UUID supplierId,
        String separator,
        boolean decimalComma,
        boolean includeHeader,
        boolean custom,
        List<OrderFormatColumnDto> columns) {}
