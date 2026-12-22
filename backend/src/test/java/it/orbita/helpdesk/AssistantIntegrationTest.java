package it.orbita.helpdesk;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Risposte automatiche nella chat Domande, con un modello finto al posto del servizio esterno. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AssistantIntegrationTest {

    private static final String QUESTIONS = "/api/v1/customer-area/questions";
    private static final List<String> CALLS = new CopyOnWriteArrayList<>();
    private static final HttpServer MODEL = model();

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    TenantService tenants;

    private UUID salon;

    @DynamicPropertySource
    static void model(DynamicPropertyRegistry registry) {
        registry.add(
                "orbita.assistant.base-url",
                () -> "http://127.0.0.1:" + MODEL.getAddress().getPort());
        registry.add("orbita.assistant.api-key", () -> "chiave-di-prova");
    }

    @AfterAll
    static void stop() {
        MODEL.stop(0);
    }

    @BeforeEach
    void setUp() {
        CALLS.clear();
        salon = tenants.create(new CreateTenantRequest(
                        "Salone " + UUID.randomUUID(), Sector.HAIRDRESSER, Set.of(ModuleCode.AGENDA)))
                .id();
    }

    @Test
    void aStandardQuestionGetsAnAnswerUntilTheCustomerWantsAPerson() throws Exception {
        settings(true);
        String token = ask("Avete il parcheggio?");

        JsonNode talk = waitForMessages(token, 2);
        assertThat(talk.at("/messages/1/automatic").asBoolean()).isTrue();
        assertThat(talk.at("/messages/1/body").asString()).isEqualTo("Si', nel cortile.");
        assertThat(talk.get("status").asString()).isEqualTo("ANSWERED");
        // Al servizio esterno vanno le informazioni dell'azienda, non i dati di chi scrive.
        assertThat(CALLS)
                .singleElement()
                .asString()
                .contains("Parcheggio nel cortile", "Avete il parcheggio?")
                .doesNotContain("Marta", "marta@example.com");

        assertThat(call(post(QUESTIONS + "/" + token + "/operator"), "")
                        .get("status")
                        .asString())
                .isEqualTo("OPEN");
        call(post(QUESTIONS + "/" + token + "/messages"), "{\"message\":\"Avete il parcheggio?\"}");
        Thread.sleep(500);
        assertThat(CALLS).hasSize(1);
    }

    @Test
    void whatItDoesNotKnowStaysWithTheStaff() throws Exception {
        settings(true);
        String token = ask("Dov'e' il mio ordine?");

        waitForCalls(1);
        Thread.sleep(300);
        JsonNode talk = call(get(QUESTIONS + "/" + token), "");
        assertThat(talk.get("messages")).hasSize(1);
        assertThat(talk.get("status").asString()).isEqualTo("OPEN");
    }

    @Test
    void theCompanyCanTurnItOff() throws Exception {
        settings(false);
        assertThat(call(get(QUESTIONS), "").get("assistant").asBoolean()).isFalse();
        ask("Avete il parcheggio?");
        Thread.sleep(500);
        assertThat(CALLS).isEmpty();
    }

    private void settings(boolean enabled) throws Exception {
        mvc.perform(put("/api/v1/support/settings")
                .with(TestTokens.staffOf(salon, "LOCATIONS_CONFIGURE"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(
                        Map.of("assistantEnabled", enabled, "assistantNotes", "Parcheggio nel cortile"))));
    }

    private String ask(String message) throws Exception {
        String email = "marta@example.com";
        return call(
                        post(QUESTIONS),
                        json.writeValueAsString(Map.of("name", "Marta Neri", "email", email, "message", message)))
                .get("token")
                .asString();
    }

    private JsonNode waitForMessages(String token, int count) throws Exception {
        long end = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        JsonNode talk = call(get(QUESTIONS + "/" + token), "");
        while (talk.get("messages").size() < count && System.nanoTime() < end) {
            Thread.sleep(50);
            talk = call(get(QUESTIONS + "/" + token), "");
        }
        assertThat(talk.get("messages")).hasSize(count);
        return talk;
    }

    private static void waitForCalls(int count) throws InterruptedException {
        long end = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (CALLS.size() < count && System.nanoTime() < end) {
            Thread.sleep(50);
        }
        assertThat(CALLS).hasSize(count);
    }

    private JsonNode call(MockHttpServletRequestBuilder request, String body) throws Exception {
        return json.readTree(mvc.perform(request.header(TenantFilter.HEADER, salon)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private static HttpServer model() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/chat/completions", exchange -> {
                String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                CALLS.add(request);
                String content = request.contains("Avete il parcheggio?")
                        ? "{\\\"known\\\":true,\\\"answer\\\":\\\"Si', nel cortile.\\\"}"
                        : "{\\\"known\\\":false,\\\"answer\\\":\\\"\\\"}";
                byte[] answer = ("{\"choices\":[{\"message\":{\"content\":\"" + content + "\"}}]}")
                        .getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, answer.length);
                try (var out = exchange.getResponseBody()) {
                    out.write(answer);
                }
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
