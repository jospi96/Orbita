package it.orbita.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import it.orbita.shared.config.SecurityConfig;
import it.orbita.shared.web.ProblemWriter;

/**
 * Configurazione per i test {@code @WebMvcTest}: la stessa sicurezza dell'applicazione e un
 * orologio fisso per i timestamp dei Problem Details.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import({SecurityConfig.class, ProblemWriter.class})
public class WebTestConfig {

    public static final Instant NOW = Instant.parse("2027-01-11T07:00:00Z");

    @Bean
    Clock clock() {
        return Clock.fixed(NOW, ZoneOffset.UTC);
    }
}
