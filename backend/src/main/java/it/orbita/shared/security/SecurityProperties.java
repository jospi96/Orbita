package it.orbita.shared.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurazione della sicurezza ({@code orbita.security}).
 *
 * @param jwt firma e durata dei token
 * @param bootstrap super admin creato al primo avvio se non ne esiste nessuno
 * @param login limite ai login sbagliati
 * @param requireHttps rimanda le richieste HTTP su HTTPS (in produzione, anche dietro un proxy)
 */
@ConfigurationProperties("orbita.security")
public record SecurityProperties(Jwt jwt, Bootstrap bootstrap, Login login, boolean requireHttps) {

    /** Lunghezza minima del segreto HMAC-SHA256, in byte. */
    static final int MIN_SECRET_BYTES = 32;

    public SecurityProperties {
        jwt = jwt == null ? new Jwt(null, null, null, null) : jwt;
        bootstrap = bootstrap == null ? new Bootstrap(null, null, null) : bootstrap;
        login = login == null ? new Login(0, 0, null) : login;
    }

    /**
     * @param secret segreto HMAC (almeno 32 byte), da {@code ORBITA_JWT_SECRET} in produzione
     * @param issuer emittente scritto e verificato nei token
     * @param accessTokenTtl durata del token di accesso
     * @param refreshTokenTtl durata del refresh token
     */
    public record Jwt(String secret, String issuer, Duration accessTokenTtl, Duration refreshTokenTtl) {

        public Jwt {
            issuer = issuer == null ? "orbita" : issuer;
            accessTokenTtl = accessTokenTtl == null ? Duration.ofMinutes(15) : accessTokenTtl;
            refreshTokenTtl = refreshTokenTtl == null ? Duration.ofDays(30) : refreshTokenTtl;
        }

        /** Il segreto come byte, dopo aver verificato che sia abbastanza lungo. */
        public byte[] secretBytes() {
            byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < MIN_SECRET_BYTES) {
                throw new IllegalStateException("orbita.security.jwt.secret deve avere almeno " + MIN_SECRET_BYTES
                        + " byte: impostare la variabile ORBITA_JWT_SECRET");
            }
            return bytes;
        }
    }

    /**
     * @param email email del super admin iniziale; se vuota non viene creato nessuno
     * @param password password iniziale, da cambiare al primo accesso
     * @param displayName nome visualizzato
     */
    public record Bootstrap(String email, String password, String displayName) {

        public Bootstrap {
            displayName = displayName == null ? "Super admin" : displayName;
        }

        public boolean enabled() {
            return email != null && !email.isBlank() && password != null && !password.isBlank();
        }
    }

    /**
     * Limite ai login sbagliati: oltre il massimo nella finestra, l'email o l'indirizzo IP restano
     * bloccati finche' i tentativi piu' vecchi non escono dalla finestra.
     *
     * @param maxFailuresPerEmail login sbagliati ammessi per la stessa email
     * @param maxFailuresPerIp login sbagliati ammessi dallo stesso indirizzo IP
     * @param window durata della finestra
     */
    public record Login(int maxFailuresPerEmail, int maxFailuresPerIp, Duration window) {

        public Login {
            maxFailuresPerEmail = maxFailuresPerEmail <= 0 ? 5 : maxFailuresPerEmail;
            maxFailuresPerIp = maxFailuresPerIp <= 0 ? 20 : maxFailuresPerIp;
            window = window == null ? Duration.ofMinutes(15) : window;
        }
    }
}
