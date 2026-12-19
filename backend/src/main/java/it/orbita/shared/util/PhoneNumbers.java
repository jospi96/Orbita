package it.orbita.shared.util;

import java.util.regex.Pattern;

import it.orbita.shared.exception.DomainValidationException;

/** Normalizzazione dei numeri di telefono in formato internazionale (prefisso italiano di default). */
public final class PhoneNumbers {

    public static final String DEFAULT_COUNTRY_PREFIX = "+39";

    private static final Pattern NOT_DIGIT_OR_PLUS = Pattern.compile("[^0-9+]");
    private static final Pattern VALID = Pattern.compile("\\+[0-9]{6,15}");

    private PhoneNumbers() {}

    /**
     * Rimuove spazi e separatori, converte {@code 00} in {@code +} e aggiunge il prefisso di default
     * se manca. Esempio: {@code "333 123 4567"} diventa {@code "+393331234567"}.
     *
     * @throws DomainValidationException se il risultato non e' un numero plausibile
     */
    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainValidationException("Numero di telefono obbligatorio");
        }
        String digits = NOT_DIGIT_OR_PLUS.matcher(raw).replaceAll("");
        if (digits.startsWith("00")) {
            digits = "+" + digits.substring(2);
        }
        if (!digits.startsWith("+")) {
            digits = DEFAULT_COUNTRY_PREFIX + digits;
        }
        if (!VALID.matcher(digits).matches()) {
            throw new DomainValidationException("Numero di telefono non valido: " + raw);
        }
        return digits;
    }
}
