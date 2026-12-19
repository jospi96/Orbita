package it.orbita.identity.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import it.orbita.identity.service.UserService;
import it.orbita.shared.security.SecurityProperties;

/**
 * Al primo avvio crea il super admin indicato in {@code orbita.security.bootstrap}
 * ({@code ORBITA_SUPERADMIN_EMAIL} e {@code ORBITA_SUPERADMIN_PASSWORD}). Se ne esiste gia' uno
 * non fa nulla.
 */
@Component
class SuperAdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrap.class);

    private final UserService users;
    private final SecurityProperties.Bootstrap settings;

    SuperAdminBootstrap(UserService users, SecurityProperties properties) {
        this.users = users;
        this.settings = properties.bootstrap();
    }

    @Override
    public void run(ApplicationArguments args) {
        if (settings.enabled()
                && users.createSuperAdminIfMissing(settings.email(), settings.password(), settings.displayName())) {
            log.info("Creato il super admin {}", settings.email());
        }
    }
}
