package it.orbita;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Avvia il contesto: verifica che lo schema Flyway corrisponda alle entita' (ddl-auto=validate). */
@SpringBootTest
@ActiveProfiles("test")
class OrbitaApplicationTests {

    @Test
    void contextLoads() {
        // Il test fallisce se il contesto o la validazione dello schema non partono.
    }
}
