package it.orbita.ecommerce.payment;

import java.io.Serial;

import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.shared.exception.BusinessRuleException;

/** Il provider dei pagamenti non risponde o rifiuta la richiesta (es. chiavi sbagliate). */
public class PaymentException extends BusinessRuleException {

    @Serial
    private static final long serialVersionUID = 1L;

    public PaymentException(String message) {
        super(EcommerceErrorCode.PAYMENT_FAILED, message);
    }
}
