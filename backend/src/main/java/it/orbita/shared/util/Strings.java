package it.orbita.shared.util;

import it.orbita.shared.exception.DomainValidationException;

/** Utility minime sulle stringhe. */
public final class Strings {

    private Strings() {}

    /** {@code null} se la stringa e' nulla o vuota, altrimenti la stringa senza spazi ai lati. */
    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** Stringa obbligatoria senza spazi ai lati. */
    public static String requireText(String value, String field) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new DomainValidationException(field + " obbligatorio");
        }
        return trimmed;
    }
}
