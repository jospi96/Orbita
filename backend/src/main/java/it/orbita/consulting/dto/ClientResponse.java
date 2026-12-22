package it.orbita.consulting.dto;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Azienda cliente con i referenti. */
public record ClientResponse(
        UUID id,
        String name,
        @Nullable String vatId,
        @Nullable String taxCode,
        @Nullable String sdiCode,
        @Nullable String pec,
        @Nullable String line,
        @Nullable String postalCode,
        @Nullable String city,
        @Nullable String province,
        String country,
        int paymentDays,
        boolean endOfMonth,
        @Nullable ServiceVatDto vat,
        @Nullable String notes,
        boolean active,
        List<ClientContactDto> contacts) {}
