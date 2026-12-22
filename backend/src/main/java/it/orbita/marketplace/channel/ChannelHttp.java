package it.orbita.marketplace.channel;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import it.orbita.marketplace.exception.ChannelException;

/** Chiamate JSON a un canale: traduce ogni errore in un messaggio comprensibile e tiene i token in memoria. */
final class ChannelHttp {

    private static final Logger LOG = LoggerFactory.getLogger(ChannelHttp.class);
    /** Un token si rinnova un po' prima della scadenza. */
    private static final Duration MARGIN = Duration.ofMinutes(5);

    private final String channel;
    private final RestClient http;
    private final JsonMapper json;
    private final Clock clock;
    private final Map<String, Token> tokens = new ConcurrentHashMap<>();

    private record Token(String value, Instant expiresAt) {}

    ChannelHttp(String channel, RestClient.Builder http, JsonMapper json, Clock clock) {
        this.channel = channel;
        this.http = http.build();
        this.json = json;
        this.clock = clock;
    }

    /** Client con tempi massimi: un canale lento non deve fermare gli altri. */
    static RestClient.Builder builder() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(30));
        return RestClient.builder().requestFactory(factory);
    }

    /** Token di accesso ricavato da quello di lunga durata dell'azienda (OAuth, {@code refresh_token}). */
    String token(URI uri, MultiValueMap<String, String> form, Consumer<HttpHeaders> headers, String cacheKey) {
        Token known = tokens.get(cacheKey);
        if (known != null && known.expiresAt().isAfter(clock.instant())) {
            return known.value();
        }
        JsonNode answer = read(
                () -> http.post()
                        .uri(uri)
                        .headers(headers)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .accept(MediaType.APPLICATION_JSON)
                        .body(form)
                        .retrieve()
                        .body(String.class),
                true);
        String value = answer.path("access_token").asString("");
        if (value.isBlank()) {
            throw ChannelException.unavailable(channel + " non ha accettato le credenziali: controlla l'estensione");
        }
        Duration life =
                Duration.ofSeconds(answer.path("expires_in").asLong(3600)).minus(MARGIN);
        tokens.put(cacheKey, new Token(value, clock.instant().plus(life)));
        return value;
    }

    JsonNode send(HttpMethod method, URI uri, Consumer<HttpHeaders> headers, @Nullable JsonNode body) {
        return read(
                () -> {
                    RestClient.RequestBodySpec request =
                            http.method(method).uri(uri).headers(headers).accept(MediaType.APPLICATION_JSON);
                    if (body != null) {
                        request.contentType(MediaType.APPLICATION_JSON).body(json.writeValueAsString(body));
                    }
                    return request.retrieve().body(String.class);
                },
                false);
    }

    ObjectNode object() {
        return json.createObjectNode();
    }

    /** Corpo JSON scritto come mappe e liste. */
    JsonNode tree(Object value) {
        return json.valueToTree(value);
    }

    private JsonNode read(Supplier<@Nullable String> call, boolean login) {
        try {
            String body = call.get();
            return json.readTree(body == null || body.isBlank() ? "{}" : body);
        } catch (RestClientResponseException e) {
            throw refused(e, login);
        } catch (RestClientException | JacksonException e) {
            LOG.warn("Chiamata a {} non riuscita: {}", channel, e.getMessage());
            throw ChannelException.unavailable(channel + " non risponde: riprovo piu' tardi");
        }
    }

    private ChannelException refused(RestClientResponseException e, boolean login) {
        int status = e.getStatusCode().value();
        if (login || status == 401 || status == 403) {
            LOG.warn("{} ha rifiutato le credenziali: {}", channel, status);
            String message = channel + " non ha accettato le credenziali: controlla l'estensione";
            return status == 403 && !login
                    ? ChannelException.forbidden(message)
                    : ChannelException.unavailable(message);
        }
        if (status == 429 || status >= 500) {
            return ChannelException.unavailable(channel + " non risponde o limita le chiamate: riprovo piu' tardi");
        }
        return ChannelException.refused(channel + ": " + firstError(e));
    }

    /** eBay e Amazon mettono gli errori in {@code errors[]}, con {@code longMessage} o {@code message}. */
    private String firstError(RestClientResponseException e) {
        try {
            JsonNode error =
                    json.readTree(e.getResponseBodyAsString()).path("errors").path(0);
            String text =
                    error.path("longMessage").asString(error.path("message").asString(""));
            return text.isBlank() ? "errore " + e.getStatusCode().value() : text;
        } catch (JacksonException unreadable) {
            return "errore " + e.getStatusCode().value();
        }
    }
}
