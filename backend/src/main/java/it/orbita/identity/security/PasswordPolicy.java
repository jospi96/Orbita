package it.orbita.identity.security;

import it.orbita.identity.exception.IdentityErrorCode;
import it.orbita.shared.exception.OrbitaException;

/** Regole minime sulle password scelte dallo staff. */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 10;

    private PasswordPolicy() {}

    public static String requireStrong(String password) {
        if (password == null || password.length() < MIN_LENGTH || password.isBlank()) {
            throw new OrbitaException(
                    IdentityErrorCode.WEAK_PASSWORD, "La password deve avere almeno " + MIN_LENGTH + " caratteri");
        }
        return password;
    }
}
