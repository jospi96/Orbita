package it.orbita.marketplace.util;

import org.jspecify.annotations.Nullable;

/** Codici a barre EAN, UPC e ISBN-13 (GTIN). */
public final class Gtins {

    private Gtins() {}

    /** Vero se ha 8, 12, 13 o 14 cifre e la cifra di controllo torna. */
    public static boolean isValid(@Nullable String code) {
        if (code == null || !code.matches("\\d{8}|\\d{12,14}")) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < code.length() - 1; i++) {
            int digit = code.charAt(code.length() - 2 - i) - '0';
            sum += i % 2 == 0 ? digit * 3 : digit;
        }
        return (10 - sum % 10) % 10 == code.charAt(code.length() - 1) - '0';
    }
}
