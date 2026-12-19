package it.orbita.shared.security;

/** Nomi dei claim che Orbita mette nel token di accesso. */
public final class OrbitaClaims {

    /** Id del tenant su cui l'utente lavora; assente per il super admin senza tenant scelto. */
    public static final String TENANT = "tenant";

    /** Ruoli ({@code ROLE_*}) e permessi dell'utente nel tenant del token. */
    public static final String AUTHORITIES = "authorities";

    public static final String SUPER_ADMIN = "super_admin";

    public static final String NAME = "name";

    /** Authority del super admin, valida su tutta la piattaforma. */
    public static final String ROLE_SUPER_ADMIN = "ROLE_SUPER_ADMIN";

    private OrbitaClaims() {}
}
