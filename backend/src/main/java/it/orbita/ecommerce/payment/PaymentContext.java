package it.orbita.ecommerce.payment;

import java.math.BigDecimal;

/** Dati dell'ordine che servono al metodo di pagamento. */
public record PaymentContext(String orderNumber, BigDecimal total, String currency, String companyName) {}
