package it.orbita.ecommerce.dto;

import org.jspecify.annotations.Nullable;

public record InvoiceResponse(
        String name,
        @Nullable String taxCode,
        @Nullable String vatId,
        @Nullable String sdiCode,
        @Nullable String pec,
        AddressDto address) {}
