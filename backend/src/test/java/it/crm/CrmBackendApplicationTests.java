package it.crm;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Avvia il contesto: verifica che lo schema Flyway corrisponda alle entita' (ddl-auto=validate). */
@SpringBootTest
@ActiveProfiles("test")
class CrmBackendApplicationTests {

    @Test
    void contextLoads() {
    }
}
