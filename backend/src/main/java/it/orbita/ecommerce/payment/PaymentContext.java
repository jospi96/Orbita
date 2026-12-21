package it.orbita.ecommerce.payment;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/**
 * Dati dell'ordine che servono al metodo di pagamento.
 *
 * @param orderToken segreto del link dell'ordine, per ritrovarlo dal ritorno o dal webhook
 * @param returnUrl dove torna il cliente dopo aver pagato sul sito del provider (es. PayPal)
 * @param email email del cliente, per la ricevuta del provider
 */
public record PaymentContext(
        String orderNumber,
        BigDecimal total,
        String currency,
        String companyName,
        String orderToken,
        @Nullable String returnUrl,
        String email) {}
