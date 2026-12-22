package it.orbita.ecommerce.payment;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import it.orbita.extension.spi.ExtensionSetting;

/**
 * PayPal (Orders API v2): il cliente approva il pagamento sul sito di PayPal e torna sulla pagina
 * dell'ordine, dove il backend cattura l'importo. Con "mode" = live si usa il conto reale,
 * altrimenti la sandbox.
 */
@Component
public class PayPalPayment implements PaymentMethod {

    public static final String CODE = "PAYMENT_PAYPAL";
    static final String LIVE = "https://api-m.paypal.com";
    static final String SANDBOX = "https://api-m.sandbox.paypal.com";
    private static final Logger LOG = LoggerFactory.getLogger(PayPalPayment.class);

    private final RestClient.Builder http;
    private final String baseUrlOverride;
    private final JsonMapper json;

    @Autowired
    public PayPalPayment(@Value("${orbita.payments.paypal.base-url:}") String baseUrlOverride, JsonMapper json) {
        this(RestClient.builder(), baseUrlOverride, json);
    }

    PayPalPayment(RestClient.Builder http, String baseUrlOverride, JsonMapper json) {
        this.http = http;
        this.baseUrlOverride = baseUrlOverride;
        this.json = json;
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public String displayName() {
        return "PayPal";
    }

    @Override
    public String description() {
        return "Il cliente paga con il suo conto PayPal o con carta sul sito di PayPal.";
    }

    @Override
    public List<ExtensionSetting> settings() {
        return List.of(
                ExtensionSetting.required("clientId", "Client ID"),
                ExtensionSetting.secret("clientSecret", "Secret"),
                ExtensionSetting.optional("mode", "Ambiente: live per il conto reale, vuoto per la sandbox di prova"));
    }

    @Override
    public PaymentStart start(PaymentContext context, Map<String, String> configuration) {
        if (context.returnUrl() == null) {
            throw new PaymentException("Manca l'indirizzo di ritorno per PayPal");
        }
        ObjectNode body = json.createObjectNode();
        body.put("intent", "CAPTURE");
        ObjectNode unit = body.putArray("purchase_units").addObject();
        unit.put("reference_id", context.orderNumber());
        unit.put("custom_id", context.orderToken());
        unit.put("description", context.companyName() + " - ordine " + context.orderNumber());
        ObjectNode amount = unit.putObject("amount");
        amount.put("currency_code", context.currency());
        amount.put("value", PaymentAmounts.decimal(context.total(), context.currency()));
        ObjectNode experience =
                body.putObject("payment_source").putObject("paypal").putObject("experience_context");
        experience.put("brand_name", context.companyName());
        experience.put("user_action", "PAY_NOW");
        experience.put("shipping_preference", "NO_SHIPPING");
        experience.put("return_url", context.returnUrl());
        experience.put("cancel_url", context.returnUrl());
        RestClient client = client(configuration);
        String token = accessToken(client, configuration);
        JsonNode order = call(() -> client.post()
                .uri("/v2/checkout/orders")
                .headers(h -> {
                    h.setBearerAuth(token);
                    h.set("PayPal-Request-Id", "orbita-" + context.orderToken());
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(json.writeValueAsString(body))
                .retrieve()
                .body(String.class));
        String approve = null;
        for (JsonNode link : order.path("links")) {
            String rel = link.path("rel").asString();
            if (rel.equals("payer-action") || rel.equals("approve")) {
                approve = link.path("href").asString();
            }
        }
        if (approve == null) {
            throw new PaymentException("PayPal non ha restituito il link di pagamento");
        }
        return new PaymentStart(
                PaymentStart.PaymentFlow.ONLINE,
                StripePayment.HOLD,
                Map.of(),
                order.path("id").asString(),
                Map.of("provider", "paypal", "redirectUrl", approve));
    }

    /** Se il cliente ha approvato, cattura l'importo; un ordine gia' catturato risulta pagato. */
    @Override
    public PaymentStatus confirm(String reference, Map<String, String> configuration) {
        RestClient client = client(configuration);
        String token = accessToken(client, configuration);
        JsonNode order = call(() -> client.get()
                .uri("/v2/checkout/orders/{id}", reference)
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .body(String.class));
        String status = order.path("status").asString();
        if (status.equals("APPROVED")) {
            JsonNode captured = call(() -> client.post()
                    .uri("/v2/checkout/orders/{id}/capture", reference)
                    .headers(h -> {
                        h.setBearerAuth(token);
                        h.set("PayPal-Request-Id", "orbita-capture-" + reference);
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{}")
                    .retrieve()
                    .body(String.class));
            status = captured.path("status").asString();
        }
        return switch (status) {
            case "COMPLETED" -> PaymentStatus.PAID;
            case "VOIDED" -> PaymentStatus.FAILED;
            default -> PaymentStatus.PENDING;
        };
    }

    @Override
    public boolean supportsRefunds() {
        return true;
    }

    /** Il rimborso si fa sull'incasso (capture), che si legge dall'ordine PayPal. */
    @Override
    public String refund(PaymentRefund refund, Map<String, String> configuration) {
        RestClient client = client(configuration);
        String token = accessToken(client, configuration);
        JsonNode order = call(() -> client.get()
                .uri("/v2/checkout/orders/{id}", refund.paymentReference())
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .body(String.class));
        String capture = order.path("purchase_units")
                .path(0)
                .path("payments")
                .path("captures")
                .path(0)
                .path("id")
                .asString("");
        if (capture.isEmpty()) {
            throw new PaymentException("PayPal non trova l'incasso da rimborsare");
        }
        ObjectNode body = json.createObjectNode();
        ObjectNode amount = body.putObject("amount");
        amount.put("currency_code", refund.currency());
        amount.put("value", PaymentAmounts.decimal(refund.amount(), refund.currency()));
        JsonNode created = call(() -> client.post()
                .uri("/v2/payments/captures/{id}/refund", capture)
                .headers(h -> {
                    h.setBearerAuth(token);
                    h.set("PayPal-Request-Id", refund.idempotencyKey());
                })
                .contentType(MediaType.APPLICATION_JSON)
                .body(json.writeValueAsString(body))
                .retrieve()
                .body(String.class));
        String status = created.path("status").asString();
        if (status.equals("FAILED") || status.equals("CANCELLED")) {
            throw new PaymentException("PayPal non ha accettato il rimborso");
        }
        return created.path("id").asString();
    }

    private RestClient client(Map<String, String> configuration) {
        String base = !baseUrlOverride.isBlank()
                ? baseUrlOverride
                : "live".equalsIgnoreCase(configuration.getOrDefault("mode", "").trim()) ? LIVE : SANDBOX;
        return http.clone().baseUrl(base).build();
    }

    private String accessToken(RestClient client, Map<String, String> configuration) {
        String id = configuration.get("clientId");
        String secret = configuration.get("clientSecret");
        if (id == null || secret == null || id.isBlank() || secret.isBlank()) {
            throw new PaymentException("PayPal non e' configurato: mancano Client ID o Secret");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        return call(() -> client.post()
                        .uri("/v1/oauth2/token")
                        .headers(h -> h.setBasicAuth(id, secret))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(form)
                        .retrieve()
                        .body(String.class))
                .path("access_token")
                .asString();
    }

    private JsonNode call(Supplier<String> request) {
        try {
            return json.readTree(request.get());
        } catch (RestClientException e) {
            LOG.warn("Chiamata a PayPal non riuscita: {}", e.getMessage());
            throw new PaymentException("PayPal non risponde o ha rifiutato la richiesta: riprova tra poco");
        }
    }
}
