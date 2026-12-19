package it.orbita.architecture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Il client TypeScript del frontend e' generato da {@code frontend/openapi/orbita-api.json}. Il test
 * fallisce se il file non corrisponde piu' alle API: va rigenerato con
 * {@code ./mvnw test -Dtest=OpenApiContractTest -Dorbita.openapi.write=true}, poi nel frontend
 * {@code npm run api:generate}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiContractTest {

    private static final Path SPEC = Path.of("..", "frontend", "openapi", "orbita-api.json");

    private static final JsonMapper CANONICAL = JsonMapper.builder()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .build();

    @Autowired
    MockMvc mvc;

    @Test
    void frontendSpecMatchesTheApis() throws Exception {
        String current = canonical(mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8));

        if (Boolean.getBoolean("orbita.openapi.write")) {
            Files.createDirectories(SPEC.getParent());
            Files.writeString(SPEC, current, StandardCharsets.UTF_8);
        }

        assertThat(SPEC)
                .as("OpenAPI del frontend non aggiornata: rigenerarla con -Dorbita.openapi.write=true")
                .exists();
        assertThat(Files.readString(SPEC, StandardCharsets.UTF_8))
                .as("OpenAPI del frontend non aggiornata: rigenerarla con -Dorbita.openapi.write=true")
                .isEqualTo(current);
    }

    /** Chiavi ordinate e niente server: il file cambia solo quando cambiano le API. */
    private static String canonical(String json) throws IOException {
        Map<String, Object> spec = CANONICAL.readValue(json, new TypeReference<>() {});
        spec.remove("servers");
        return CANONICAL.writeValueAsString(spec) + "\n";
    }
}
