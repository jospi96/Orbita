package it.orbita.product.util;

import java.math.BigDecimal;

/** Numeri scritti a mano o da Excel: "12,50", "12.50", "1.234,50", "1,234.50". */
public final class Decimals {

    private Decimals() {}

    public static BigDecimal parse(String text) {
        String value = text.trim().replace(" ", "").replace("\u00A0", "");
        int comma = value.lastIndexOf(',');
        int dot = value.lastIndexOf('.');
        if (comma >= 0 && dot >= 0) {
            // L'ultimo separatore e' quello dei decimali, l'altro raggruppa le migliaia.
            value = comma > dot ? value.replace(".", "").replace(',', '.') : value.replace(",", "");
        } else if (comma >= 0) {
            value = value.replace(',', '.');
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Numero non valido: " + text, e);
        }
    }
}
