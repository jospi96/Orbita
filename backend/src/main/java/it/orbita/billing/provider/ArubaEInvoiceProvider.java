package it.orbita.billing.provider;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import it.orbita.billing.model.SdiStatus;
import it.orbita.billing.spi.EInvoiceException;
import it.orbita.billing.spi.EInvoiceFile;
import it.orbita.billing.spi.EInvoiceProvider;
import it.orbita.billing.spi.SdiOutcome;
import it.orbita.extension.spi.ExtensionSetting;

/**
 * Fatturazione Elettronica di Aruba, con le API per gli utenti Premium: Aruba firma il file, lo manda
 * allo SDI e ne riporta lo stato. Il token dura 30 minuti e se ne puo' chiedere uno al minuto, quindi si
 * tiene in memoria per ogni utente.
 */
@Component
public class ArubaEInvoiceProvider implements EInvoiceProvider {

    public static final String CODE = "EINVOICE_ARUBA";
    static final String LIVE_AUTH = "https://auth.fatturazioneelettronica.aruba.it";
    static final String LIVE_API = "https://ws.fatturazioneelettronica.aruba.it";
    static final String DEMO_AUTH = "https://demoauth.fatturazioneelettronica.aruba.it";
    static final String DEMO_API = "https://demows.fatturazioneelettronica.aruba.it";

    private static final Logger LOG = LoggerFactory.getLogger(ArubaEInvoiceProvider.class);
    /** Aruba PEC S.p.A., che trasmette allo SDI per conto dell'azienda. */
    private static final String ARUBA_TAX_CODE = "01879020517";

    private static final String SUCCESS = "0000";
    /** Errori del file: riprovare con lo stesso file non serve. */
    private static final Set<String> FILE_ERRORS = Set.of("0033", "0092", "0094", "0096", "0098");

    private static final Duration TOKEN_LIFE = Duration.ofMinutes(25);

    private final RestClient http;
    private final JsonMapper json;
    private final Clock clock;
    private final Map<String, Token> tokens = new ConcurrentHashMap<>();

    private record Token(String value, Instant expiresAt) {}

    @Autowired
    public ArubaEInvoiceProvider(JsonMapper json, Clock clock) {
        this(RestClient.builder(), json, clock);
    }

    ArubaEInvoiceProvider(RestClient.Builder http, JsonMapper json, Clock clock) {
        this.http = http.build();
        this.json = json;
        this.clock = clock;
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public String displayName() {
        return "Aruba Fatturazione Elettronica";
    }

    @Override
    public String description() {
        return "Manda le fatture allo SDI con il tuo account Aruba e ne legge l'esito.";
    }

    @Override
    public List<ExtensionSetting> settings() {
        return List.of(
                ExtensionSetting.required("username", "Nome utente"),
                ExtensionSetting.secret("password", "Password"),
                ExtensionSetting.optional("mode", "Ambiente: live per inviare davvero, vuoto per la demo di Aruba"));
    }

    @Override
    public String transmitterId() {
        return ARUBA_TAX_CODE;
    }

    @Override
    public String send(EInvoiceFile file, Map<String, String> configuration) {
        ObjectNode body = json.createObjectNode();
        body.put("dataFile", Base64.getEncoder().encodeToString(file.xml().getBytes(StandardCharsets.UTF_8)));
        String token = token(configuration);
        JsonNode response = call(() -> http.post()
                .uri(URI.create(api(configuration) + "/services/invoice/upload"))
                .headers(headers -> headers.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(json.writeValueAsString(body))
                .retrieve()
                .body(String.class));
        String error = response.path("errorCode").asString("");
        String reference = response.path("uploadFileName").asString("");
        if (!error.equals(SUCCESS) || reference.isBlank()) {
            throw new EInvoiceException(
                    "Aruba non ha accettato il file (" + error + "): "
                            + response.path("errorDescription").asString("nessun dettaglio"),
                    FILE_ERRORS.contains(error));
        }
        return reference;
    }

    @Override
    public Optional<SdiOutcome> outcome(String reference, Map<String, String> configuration) {
        String token = token(configuration);
        URI uri = UriComponentsBuilder.fromUriString(api(configuration) + "/services/invoice/out/getByFilename")
                .queryParam("filename", "{filename}")
                .build(reference);
        JsonNode response = call(() -> http.get()
                .uri(uri)
                .headers(headers -> headers.setBearerAuth(token))
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(String.class));
        JsonNode invoice = response.path("invoices").path(0);
        return outcome(
                invoice.path("status").asString(""),
                invoice.path("statusDescription").asString(""));
    }

    /**
     * Stati di Aruba: numeri da 1 a 10, o il loro nome. 1 e 3 sono ancora in corso; 5 (mancata consegna)
     * per un privato vale come emessa; da 8 a 10 riguardano solo la pubblica amministrazione.
     */
    static Optional<SdiOutcome> outcome(String status, String description) {
        String message = description.isBlank() ? null : description;
        return switch (status.trim().toLowerCase(Locale.ROOT)) {
            case "2", "errore elaborazione" ->
                Optional.of(new SdiOutcome(
                        SdiStatus.REJECTED, message == null ? "Aruba non e' riuscita a elaborare il file" : message));
            case "4", "scartata" ->
                Optional.of(new SdiOutcome(
                        SdiStatus.REJECTED,
                        message == null ? "Scartata dallo SDI: il motivo e' nella notifica su Aruba" : message));
            case "5", "6", "non consegnata", "recapito impossibile" ->
                Optional.of(new SdiOutcome(SdiStatus.UNDELIVERED, message));
            case "7", "8", "9", "10", "consegnata", "accettata", "rifiutata", "decorrenza termini" ->
                Optional.of(new SdiOutcome(SdiStatus.DELIVERED, message));
            default -> Optional.empty();
        };
    }

    private String token(Map<String, String> configuration) {
        String username = configuration.getOrDefault("username", "");
        String password = configuration.getOrDefault("password", "");
        // La password fa parte della chiave: cambiandola non si usa piu' il vecchio token.
        String key = auth(configuration) + "|" + username + "|" + password.hashCode();
        Token known = tokens.get(key);
        if (known != null && known.expiresAt().isAfter(clock.instant())) {
            return known.value();
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("username", username);
        form.add("password", password);
        JsonNode response = call(() -> http.post()
                .uri(URI.create(auth(configuration) + "/auth/signin"))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .accept(MediaType.APPLICATION_JSON)
                .body(form)
                .retrieve()
                .body(String.class));
        String token = response.path("access_token").asString("");
        if (token.isBlank()) {
            throw new EInvoiceException("Aruba non ha accettato nome utente e password", false);
        }
        tokens.put(key, new Token(token, clock.instant().plus(TOKEN_LIFE)));
        return token;
    }

    private JsonNode call(Supplier<String> request) {
        try {
            String body = request.get();
            return json.readTree(body == null ? "{}" : body);
        } catch (RestClientException | JacksonException e) {
            LOG.warn("Chiamata ad Aruba non riuscita: {}", e.getMessage());
            throw new EInvoiceException(
                    "Aruba non risponde o ha rifiutato le credenziali: controlla l'estensione e riprova", false);
        }
    }

    private static boolean live(Map<String, String> configuration) {
        return "live".equalsIgnoreCase(configuration.getOrDefault("mode", "").trim());
    }

    private static String auth(Map<String, String> configuration) {
        return live(configuration) ? LIVE_AUTH : DEMO_AUTH;
    }

    private static String api(Map<String, String> configuration) {
        return live(configuration) ? LIVE_API : DEMO_API;
    }
}
