package it.orbita.helpdesk.assistant;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.HashMap;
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
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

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

    private static final String FORMAT_REMINDER = """

            Rispondi solo con un oggetto JSON: {"known": true o false, "answer": "testo per il cliente"}""";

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
        try {
            JsonNode content = ask(instructions, conversation);
            String answer = content.path("answer").asString("").strip();
            return content.path("known").asBoolean(false) && !answer.isEmpty() ? Optional.of(answer) : Optional.empty();
        } catch (RestClientException | JacksonException e) {
            LOG.warn("L'assistente non ha risposto, resta allo staff: {}", explain(e));
            return Optional.empty();
        }
    }

    /** Domanda di prova: vuoto se il servizio risponde come serve, altrimenti cosa non va. */
    public Optional<String> problem() {
        if (!configured()) {
            return Optional.of("Sul server manca la chiave ORBITA_ASSISTANT_API_KEY.");
        }
        try {
            JsonNode content =
                    ask("Informazioni: il negozio apre alle 9.", List.of(new Turn(true, "A che ora aprite?")));
            return content.path("answer").asString("").isBlank()
                    ? Optional.of("Il modello " + model + " risponde, ma non nel formato richiesto: provane un altro.")
                    : Optional.empty();
        } catch (RestClientException | JacksonException e) {
            return Optional.of(explain(e));
        }
    }

    private JsonNode ask(String instructions, List<Turn> conversation) {
        List<Map<String, String>> messages = Stream.concat(
                        Stream.of(Map.of("role", "system", "content", instructions + FORMAT_REMINDER)),
                        conversation.stream()
                                .map(turn -> Map.of(
                                        "role", turn.fromCustomer() ? "user" : "assistant", "content", turn.text())))
                .toList();
        Map<String, Object> plain = Map.of("model", model, "messages", messages);
        Map<String, Object> full = new HashMap<>(plain);
        full.put("response_format", ANSWER_FORMAT);
        full.put("reasoning_effort", "low");
        full.put("temperature", 0.2);
        full.put("max_completion_tokens", 1500);
        try {
            return send(full);
        } catch (HttpClientErrorException e) {
            // Non tutti i servizi accettano le opzioni in piu': la richiesta minima la capiscono tutti.
            if (e.getStatusCode().value() != 400 && e.getStatusCode().value() != 422) {
                throw e;
            }
            return send(plain);
        }
    }

    private JsonNode send(Map<String, Object> request) {
        String body = http.post()
                .uri("/chat/completions")
                .headers(headers -> headers.setBearerAuth(apiKey))
                .contentType(MediaType.APPLICATION_JSON)
                .body(json.writeValueAsString(request))
                .retrieve()
                .body(String.class);
        String content = json.readTree(body == null ? "{}" : body)
                .path("choices")
                .path(0)
                .path("message")
                .path("content")
                .asString("");
        // Senza formato obbligato il modello puo' aggiungere testo o ``` intorno all'oggetto.
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        return json.readTree(start >= 0 && end > start ? content.substring(start, end + 1) : "{}");
    }

    /** Causa in parole semplici, senza il testo del servizio che puo' contenere la conversazione. */
    private String explain(Exception e) {
        if (e instanceof RestClientResponseException refused) {
            int status = refused.getStatusCode().value();
            return switch (status) {
                case 401, 403 -> "Il servizio non accetta la chiave (errore " + status + ").";
                case 402 -> "Il servizio chiede un pagamento o un credito (errore 402).";
                case 404 -> "Indirizzo o modello non trovato (errore 404): controlla il modello " + model + ".";
                case 429 -> "Finite le richieste gratuite per ora (errore 429): riprova piu' tardi.";
                default -> "Il servizio ha risposto con l'errore " + status + ".";
            };
        }
        return e instanceof JacksonException
                ? "Il servizio ha dato una risposta che non si legge."
                : "Il servizio non e' raggiungibile: controlla l'indirizzo.";
    }
}
