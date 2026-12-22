package it.orbita.ecommerce.payment;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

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

import it.orbita.extension.spi.ExtensionSetting;

/**
 * Carta e altri metodi tramite Stripe, con il modulo di pagamento (Payment Element) dentro il
 * checkout. Il backend crea un PaymentIntent e lo verifica con le chiavi dell'azienda; l'ordine e'
 * pagato solo quando Stripe lo conferma (ritorno del cliente o webhook {@code payment_intent.succeeded}).
 */
@Component
public class StripePayment implements PaymentMethod {

    public static final String CODE = "PAYMENT_STRIPE";
    static final Duration HOLD = Duration.ofMinutes(30);
    private static final Duration SIGNATURE_TOLERANCE = Duration.ofMinutes(5);
    private static final Logger LOG = LoggerFactory.getLogger(StripePayment.class);

    private final RestClient http;
    private final JsonMapper json;
    private final Clock clock;

    @Autowired
    public StripePayment(
            @Value("${orbita.payments.stripe.base-url:https://api.stripe.com}") String baseUrl,
            JsonMapper json,
            Clock clock) {
        this(RestClient.builder().baseUrl(baseUrl), json, clock);
    }

    StripePayment(RestClient.Builder http, JsonMapper json, Clock clock) {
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
        return "Carta di credito (Stripe)";
    }

    @Override
    public String description() {
        return "Carte, Apple Pay, Google Pay e gli altri metodi attivi sul conto Stripe dell'azienda.";
    }

    @Override
    public List<ExtensionSetting> settings() {
        return List.of(
                ExtensionSetting.required("publishableKey", "Chiave pubblicabile (pk_...)"),
                ExtensionSetting.secret("secretKey", "Chiave segreta (sk_...)"),
                new ExtensionSetting("webhookSecret", "Segreto del webhook (whsec_...), facoltativo", true, false));
    }

    @Override
    public PaymentStart start(PaymentContext context, Map<String, String> configuration) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("amount", String.valueOf(PaymentAmounts.minorUnits(context.total(), context.currency())));
        form.add("currency", context.currency().toLowerCase(Locale.ROOT));
        form.add("automatic_payment_methods[enabled]", "true");
        form.add("description", context.companyName() + " - ordine " + context.orderNumber());
        form.add("receipt_email", context.email());
        form.add("metadata[order_number]", context.orderNumber());
        form.add("metadata[order_token]", context.orderToken());
        JsonNode intent = call(() -> http.post()
                .uri("/v1/payment_intents")
                .headers(h -> {
                    h.setBasicAuth(secretKey(configuration), "");
                    h.set("Idempotency-Key", "orbita-" + context.orderToken());
                })
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(String.class));
        return new PaymentStart(
                PaymentStart.PaymentFlow.ONLINE,
                HOLD,
                Map.of(),
                intent.path("id").asString(),
                Map.of(
                        "provider", "stripe",
                        "publishableKey", configuration.getOrDefault("publishableKey", ""),
                        "clientSecret", intent.path("client_secret").asString()));
    }

    @Override
    public PaymentStatus confirm(String reference, Map<String, String> configuration) {
        JsonNode intent = call(() -> http.get()
                .uri("/v1/payment_intents/{id}", reference)
                .headers(h -> h.setBasicAuth(secretKey(configuration), ""))
                .retrieve()
                .body(String.class));
        return switch (intent.path("status").asString()) {
            case "succeeded" -> PaymentStatus.PAID;
            case "canceled" -> PaymentStatus.FAILED;
            default -> PaymentStatus.PENDING;
        };
    }

    @Override
    public Optional<String> paidByWebhook(Map<String, String> headers, String body, Map<String, String> configuration) {
        String secret = configuration.get("webhookSecret");
        String signature = headers.get("stripe-signature");
        if (secret == null || secret.isBlank() || signature == null || !validSignature(signature, body, secret)) {
            LOG.warn("Webhook Stripe rifiutato: firma mancante o non valida");
            return Optional.empty();
        }
        JsonNode event = json.readTree(body);
        if (!"payment_intent.succeeded".equals(event.path("type").asString())) {
            return Optional.empty();
        }
        return Optional.of(event.path("data").path("object").path("id").asString());
    }

    @Override
    public boolean supportsRefunds() {
        return true;
    }

    @Override
    public String refund(PaymentRefund refund, Map<String, String> configuration) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("payment_intent", refund.paymentReference());
        form.add("amount", String.valueOf(PaymentAmounts.minorUnits(refund.amount(), refund.currency())));
        JsonNode created = call(() -> http.post()
                .uri("/v1/refunds")
                .headers(h -> {
                    h.setBasicAuth(secretKey(configuration), "");
                    h.set("Idempotency-Key", refund.idempotencyKey());
                })
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(String.class));
        String status = created.path("status").asString();
        if (status.equals("failed") || status.equals("canceled")) {
            throw new PaymentException("Stripe non ha accettato il rimborso");
        }
        return created.path("id").asString();
    }

    /** Firma {@code t=...,v1=...}: HMAC-SHA256 di "t.body" con il segreto del webhook, entro 5 minuti. */
    boolean validSignature(String header, String body, String secret) {
        String timestamp = null;
        List<String> signatures = new java.util.ArrayList<>();
        for (String part : header.split(",")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length == 2 && kv[0].equals("t")) {
                timestamp = kv[1];
            } else if (kv.length == 2 && kv[0].equals("v1")) {
                signatures.add(kv[1]);
            }
        }
        if (timestamp == null || signatures.isEmpty()) {
            return false;
        }
        try {
            long seconds = Long.parseLong(timestamp);
            if (Math.abs(clock.instant().getEpochSecond() - seconds) > SIGNATURE_TOLERANCE.toSeconds()) {
                return false;
            }
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal((timestamp + "." + body).getBytes(StandardCharsets.UTF_8));
            return signatures.stream().anyMatch(candidate -> {
                try {
                    return MessageDigest.isEqual(expected, HexFormat.of().parseHex(candidate));
                } catch (IllegalArgumentException e) {
                    return false;
                }
            });
        } catch (NumberFormatException | NoSuchAlgorithmException | InvalidKeyException e) {
            return false;
        }
    }

    private static String secretKey(Map<String, String> configuration) {
        String key = configuration.get("secretKey");
        if (key == null || key.isBlank()) {
            throw new PaymentException("Stripe non e' configurato: manca la chiave segreta");
        }
        return key;
    }

    private JsonNode call(java.util.function.Supplier<String> request) {
        try {
            return json.readTree(request.get());
        } catch (RestClientException e) {
            LOG.warn("Chiamata a Stripe non riuscita: {}", e.getMessage());
            throw new PaymentException("Stripe non risponde o ha rifiutato la richiesta: riprova tra poco");
        }
    }
}
