package it.orbita.shared.config;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import it.orbita.shared.security.CurrentUser;

/**
 * Valorizza automaticamente i campi di audit di {@link it.orbita.shared.entity.BaseEntity}.
 * Le date arrivano dal {@link Clock} dell'applicazione, cosi' i test possono fissarle.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaAuditing(auditorAwareRef = "auditorAware", dateTimeProviderRef = "auditingDateTimeProvider")
public class JpaAuditingConfig {

    /** Autore delle modifiche senza utente autenticato: job, listener, avvio, prenotazioni online. */
    public static final String SYSTEM_AUDITOR = "system";

    @Bean
    AuditorAware<String> auditorAware() {
        return () -> Optional.of(CurrentUser.id().map(UUID::toString).orElse(SYSTEM_AUDITOR));
    }

    @Bean
    DateTimeProvider auditingDateTimeProvider(Clock clock) {
        return () -> Optional.of(OffsetDateTime.now(clock));
    }
}
