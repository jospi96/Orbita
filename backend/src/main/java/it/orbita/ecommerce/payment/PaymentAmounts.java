package it.orbita.ecommerce.payment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;

/** Importi nel formato dei provider: unita' minime (centesimi) o stringa con i decimali della valuta. */
final class PaymentAmounts {

    private PaymentAmounts() {}

    static long minorUnits(BigDecimal amount, String currency) {
        int digits = Math.max(Currency.getInstance(currency).getDefaultFractionDigits(), 0);
        return amount.setScale(digits, RoundingMode.HALF_UP)
                .movePointRight(digits)
                .longValueExact();
    }

    static String decimal(BigDecimal amount, String currency) {
        int digits = Math.max(Currency.getInstance(currency).getDefaultFractionDigits(), 0);
        return amount.setScale(digits, RoundingMode.HALF_UP).toPlainString();
    }
}
