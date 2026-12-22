package it.orbita.shared.util;

import java.math.BigInteger;

/** Controllo dei codici IBAN, gia' senza spazi e in maiuscolo. */
public final class Ibans {

    private static final BigInteger CHECK = BigInteger.valueOf(97);
    private static final int ITALIAN_LENGTH = 27;

    private Ibans() {}

    /** Vero se forma e cifre di controllo sono giuste; per l'Italia conta anche la lunghezza. */
    public static boolean isValid(String iban) {
        if (!iban.matches("[A-Z]{2}\\d{2}[A-Z0-9]{11,30}")
                || iban.startsWith("IT") && iban.length() != ITALIAN_LENGTH) {
            return false;
        }
        StringBuilder digits = new StringBuilder();
        for (char c : (iban.substring(4) + iban.substring(0, 4)).toCharArray()) {
            digits.append(Character.getNumericValue(c));
        }
        return new BigInteger(digits.toString()).mod(CHECK).equals(BigInteger.ONE);
    }
}
