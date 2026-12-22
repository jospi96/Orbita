package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.QuotePaymentMode;
import it.orbita.ecommerce.model.QuoteStatus;

/**
 * Preventivo nel back office.
 *
 * @param url link per il cliente; nullo se l'insegna non ha ancora un dominio
 * @param extensionAskedAt quando il cliente ha chiesto una proroga ancora da valutare
 */
public record QuoteResponse(
        UUID id,
        String number,
        String token,
        @Nullable String url,
        QuoteStatus status,
        boolean expired,
        UUID storefrontId,
        String language,
        String currency,
        String email,
        String firstName,
        String lastName,
        @Nullable String phone,
        LocalDate validUntil,
        QuotePaymentMode paymentMode,
        @Nullable String customerMessage,
        @Nullable String internalNote,
        Instant issuedAt,
        @Nullable Instant sentAt,
        @Nullable Instant acceptedAt,
        @Nullable Instant extensionAskedAt,
        @Nullable String extensionNote,
        @Nullable UUID orderId,
        @Nullable String orderNumber,
        List<QuoteLineResponse> lines,
        BigDecimal subtotal,
        BigDecimal shipping,
        BigDecimal total) {}
