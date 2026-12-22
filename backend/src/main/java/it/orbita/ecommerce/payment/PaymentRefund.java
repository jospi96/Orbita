package it.orbita.ecommerce.payment;

import java.math.BigDecimal;

/**
 * Rimborso da chiedere al provider del pagamento.
 *
 * @param paymentReference riferimento del pagamento da rimborsare
 * @param idempotencyKey uguale se si ritenta lo stesso rimborso: il provider non lo fa due volte
 */
public record PaymentRefund(String paymentReference, BigDecimal amount, String currency, String idempotencyKey) {}
