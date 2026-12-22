package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.OfferStatus;

/**
 * Offerta vista dal cliente che apre il link.
 *
 * @param revision versione da indicare nella risposta
 */
public record PublicOfferResponse(
        String companyName,
        String number,
        int revision,
        OfferStatus status,
        boolean expired,
        String clientName,
        String contactName,
        String title,
        @Nullable LocalDate startsOn,
        @Nullable LocalDate endsOn,
        LocalDate validUntil,
        String payment,
        @Nullable String message,
        @Nullable String terms,
        List<PublicOfferLine> lines,
        BigDecimal total) {}
