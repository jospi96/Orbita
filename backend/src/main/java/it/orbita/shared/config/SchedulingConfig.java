package it.orbita.shared.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Abilita i job schedulati; disattivabile con {@code orbita.scheduling.enabled=false} (es. nei test). */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "orbita.scheduling.enabled", havingValue = "true", matchIfMissing = true)
class SchedulingConfig {}
