package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.QuoteStatus;

public record QuoteSummaryResponse(
        UUID id,
        String number,
        QuoteStatus status,
        boolean expired,
        boolean extensionAsked,
        Instant issuedAt,
        LocalDate validUntil,
        String customerName,
        String email,
        BigDecimal total,
        String currency,
        @Nullable String orderNumber) {}
