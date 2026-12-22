package it.orbita.shared.util;

import java.util.Locale;
import java.util.regex.Pattern;

/** Controlli formali sui codici fiscali italiani. */
public final class TaxIds {

    private static final Pattern VAT_ID = Pattern.compile("\\d{11}");
    /** Sedici caratteri; alcune cifre diventano lettere nei casi di omocodia. */
    private static final Pattern PERSONAL =
            Pattern.compile("[A-Z]{6}[0-9LMNPQRSTUV]{2}[A-Z][0-9LMNPQRSTUV]{2}[A-Z][0-9LMNPQRSTUV]{3}[A-Z]");

    private TaxIds() {}

    /** Maiuscolo, senza spazi e senza il prefisso IT davanti a una partita IVA. */
    public static String normalize(String value) {
        String compact = value.replaceAll("[\\s.-]", "").toUpperCase(Locale.ROOT);
        return compact.matches("IT\\d{11}") ? compact.substring(2) : compact;
    }

    /** Partita IVA italiana di undici cifre, con la cifra di controllo giusta. */
    public static boolean isVatId(String value) {
        if (!VAT_ID.matcher(value).matches()) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < value.length(); i++) {
            int digit = value.charAt(i) - '0';
            if (i % 2 == 1) {
                digit = digit * 2 > 9 ? digit * 2 - 9 : digit * 2;
            }
            sum += digit;
        }
        return sum % 10 == 0;
    }

    /** Codice fiscale di una persona, oppure di una societa' o associazione (undici cifre). */
    public static boolean isTaxCode(String value) {
        return PERSONAL.matcher(value).matches() || isVatId(value);
    }
}
