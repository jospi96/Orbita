package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.QuotePaymentMode;
import it.orbita.ecommerce.model.QuoteStatus;

/**
 * Preventivo aperto dal link del cliente, con le scelte per comprarlo.
 *
 * @param revision versione che il cliente sta guardando, da rimandare con la conferma
 * @param allCountries vero se si spedisce anche nei paesi non elencati
 * @param orderToken link dell'ordine, se il preventivo e' gia' stato comprato
 */
public record PublicQuoteResponse(
        String number,
        int revision,
        QuoteStatus status,
        boolean expired,
        boolean extensionAsked,
        LocalDate validUntil,
        QuotePaymentMode paymentMode,
        @Nullable String message,
        String currency,
        String email,
        String firstName,
        String lastName,
        @Nullable String phone,
        List<PublicQuoteLine> lines,
        BigDecimal subtotal,
        BigDecimal shipping,
        BigDecimal total,
        boolean needsDelivery,
        List<String> countries,
        boolean allCountries,
        List<PickupOption> pickupPoints,
        List<PaymentOption> paymentMethods,
        @Nullable String orderToken) {}
