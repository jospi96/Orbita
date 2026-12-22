package it.orbita.consulting.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Importi delle righe, arrotondati al centesimo. */
public final class Amounts {

    private Amounts() {}

    public static BigDecimal total(BigDecimal rate, BigDecimal quantity) {
        return rate.multiply(quantity).setScale(2, RoundingMode.HALF_UP);
    }
}
