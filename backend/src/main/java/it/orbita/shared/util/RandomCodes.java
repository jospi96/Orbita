package it.orbita.shared.util;

import java.security.SecureRandom;
import java.util.Base64;

/** Codici casuali non indovinabili. */
public final class RandomCodes {

    /** Senza caratteri che si confondono al telefono (0/O, 1/I). */
    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    private static final int SECRET_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private RandomCodes() {}

    /** Codice da leggere al telefono, es. "AS-7KQ2MZ4P": non dice quanti ne esistono. */
    public static String readable(String prefix, int length) {
        StringBuilder code = new StringBuilder(prefix);
        for (int i = 0; i < length; i++) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    /** Segreto da mettere in un link. */
    public static String secret() {
        byte[] bytes = new byte[SECRET_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
