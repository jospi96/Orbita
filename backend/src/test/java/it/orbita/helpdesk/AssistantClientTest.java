package it.orbita.helpdesk;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

import it.orbita.helpdesk.assistant.AssistantClient;
import it.orbita.helpdesk.assistant.AssistantClient.Turn;

import static org.assertj.core.api.Assertions.assertThat;

/** Servizi compatibili con OpenAI che non accettano tutte le opzioni o rifiutano la richiesta. */
class AssistantClientTest {

    private HttpServer server;
    private boolean strict;
    private int status = 200;
    private int calls;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            calls++;
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            int code = strict && request.contains("response_format") ? 400 : status;
            byte[] body = """
                    {"choices":[{"message":{"content":"Ecco: ```json {\\"known\\":true,\\"answer\\":\\"Alle 9\\"} ```"}}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(code, body.length);
            try (var out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void retriesWithoutTheOptionsTheServiceRefuses() {
        strict = true;
        assertThat(client("chiave").answer("Informazioni", List.of(new Turn(true, "A che ora aprite?"))))
                .contains("Alle 9");
        assertThat(calls).isEqualTo(2);
        assertThat(client("chiave").problem()).isEmpty();
    }

    @Test
    void saysWhatIsWrong() {
        assertThat(client("").problem()).get().asString().contains("ORBITA_ASSISTANT_API_KEY");
        status = 401;
        assertThat(client("chiave").problem()).get().asString().contains("non accetta la chiave");
        status = 429;
        assertThat(client("chiave").problem()).get().asString().contains("richieste gratuite");
    }

    private AssistantClient client(String key) {
        return new AssistantClient(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                key,
                "modello",
                JsonMapper.builder().build());
    }
}
