package it.crm;

import java.io.IOException;
import java.nio.file.Path;

import javax.sql.DataSource;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * Avvio locale senza Docker: PostgreSQL embedded (dati in backend/.local-db) + profilo "demo".
 * Da IntelliJ: run configuration "CRM locale". Da terminale: mvnw spring-boot:test-run.
 * Con Docker si puo' usare invece docker compose + CrmBackendApplication.
 */
public class LocalCrmApplication {

    public static void main(String[] args) {
        SpringApplication.from(CrmBackendApplication::main)
                .with(LocalDatabase.class)
                .withAdditionalProfiles("demo")
                .run(args);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class LocalDatabase {

        @Bean(destroyMethod = "close")
        EmbeddedPostgres embeddedPostgres() throws IOException {
            return EmbeddedPostgres.builder()
                    .setPort(5432)
                    .setDataDirectory(Path.of(".local-db"))
                    .setCleanDataDirectory(false)
                    .start();
        }

        @Bean
        DataSource dataSource(EmbeddedPostgres postgres) {
            return postgres.getPostgresDatabase();
        }
    }
}
