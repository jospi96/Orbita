package it.orbita.helpdesk.assistant;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Modello linguistico dietro un'API compatibile con quella di OpenAI (predefinita Groq, che ha un piano
 * gratuito). Senza chiave e' spento. Se non risponde, o ha finito le richieste gratuite, tocca allo staff.
 */
@Component
public class AssistantClient {

    private static final Logger LOG = LoggerFactory.getLogger(AssistantClient.class);

    private static final Map<String, Object> ANSWER_FORMAT = Map.of(
            "type",
            "json_schema",
            "json_schema",
            Map.of(
                    "name",
                    "answer",
                    "strict",
                    true,
                    "schema",
                    Map.of(
                            "type",
                            "object",
                            "properties",
                            Map.of(
                                    "known", Map.of("type", "boolean"),
                                    "answer", Map.of("type", "string")),
                            "required",
                            List.of("known", "answer"),
                            "additionalProperties",
                            false)));

    private final RestClient http;
    private final JsonMapper json;
    private final String apiKey;
    private final String model;

    public AssistantClient(
            @Value("${orbita.assistant.base-url}") String baseUrl,
            @Value("${orbita.assistant.api-key}") String apiKey,
            @Value("${orbita.assistant.model}") String model,
            JsonMapper json) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.http = RestClient.builder()
                .baseUrl(baseUrl.replaceAll("/+$", ""))
                .requestFactory(factory)
                .build();
        this.apiKey = apiKey.strip();
        this.model = model;
        this.json = json;
    }

    /** Battuta della conversazione. */
    public record Turn(boolean fromCustomer, String text) {}

    public boolean configured() {
        return !apiKey.isEmpty();
    }

    /** La risposta, o vuoto se il modello non la sa o non e' raggiungibile. */
    public Optional<String> answer(String instructions, List<Turn> conversation) {
        List<Map<String, String>> messages = Stream.concat(
                        Stream.of(Map.of("role", "system", "content", instructions)),
                        conversation.stream()
                                .map(turn -> Map.of(
                                        "role", turn.fromCustomer() ? "user" : "assistant", "content", turn.text())))
                .toList();
        try {
            String body = http.post()
                    .uri("/chat/completions")
                    .headers(headers -> headers.setBearerAuth(apiKey))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(json.writeValueAsString(Map.of(
                            "model",
                            model,
                            "messages",
                            messages,
                            "response_format",
                            ANSWER_FORMAT,
                            "reasoning_effort",
                            "low",
                            "temperature",
                            0.2,
                            "max_completion_tokens",
                            1500)))
                    .retrieve()
                    .body(String.class);
            JsonNode content = json.readTree(json.readTree(body == null ? "{}" : body)
                    .path("choices")
                    .path(0)
                    .path("message")
                    .path("content")
                    .asString("{}"));
            String answer = content.path("answer").asString("").strip();
            return content.path("known").asBoolean(false) && !answer.isEmpty() ? Optional.of(answer) : Optional.empty();
        } catch (RestClientException | JacksonException e) {
            LOG.warn(
                    "L'assistente non ha risposto, resta allo staff: {}",
                    e.getClass().getSimpleName());
            LOG.debug("Dettaglio", e);
            return Optional.empty();
        }
    }
}
