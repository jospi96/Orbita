package it.orbita.ecommerce.payment;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class StripePaymentTest {

    private static final Instant NOW = Instant.parse("2027-03-01T10:00:00Z");
    private static final Map<String, String> CONFIG =
            Map.of("publishableKey", "pk_test_1", "secretKey", "sk_test_1", "webhookSecret", "whsec_1");

    private MockRestServiceServer server;
    private StripePayment stripe;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://stripe.test");
        server = MockRestServiceServer.bindTo(builder).build();
        stripe = new StripePayment(builder, JsonMapper.builder().build(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void startCreatesAPaymentIntentInMinorUnits() {
        server.expect(requestTo("https://stripe.test/v1/payment_intents"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Idempotency-Key", "orbita-tok"))
                .andExpect(header("Authorization", "Basic c2tfdGVzdF8xOg=="))
                .andExpect(content().formDataContains(Map.of("amount", "4590", "currency", "eur")))
                .andRespond(withSuccess(
                        "{\"id\":\"pi_1\",\"client_secret\":\"pi_1_secret_2\"}", MediaType.APPLICATION_JSON));

        PaymentStart start = stripe.start(context(), CONFIG);

        assertThat(start.flow()).isEqualTo(PaymentStart.PaymentFlow.ONLINE);
        assertThat(start.reference()).isEqualTo("pi_1");
        assertThat(start.holdFor()).isEqualTo(StripePayment.HOLD);
        assertThat(start.action())
                .containsEntry("provider", "stripe")
                .containsEntry("publishableKey", "pk_test_1")
                .containsEntry("clientSecret", "pi_1_secret_2");
        server.verify();
    }

    @Test
    void confirmReadsTheIntentStatus() {
        server.expect(requestTo("https://stripe.test/v1/payment_intents/pi_1"))
                .andRespond(withSuccess("{\"id\":\"pi_1\",\"status\":\"succeeded\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://stripe.test/v1/payment_intents/pi_2"))
                .andRespond(withSuccess(
                        "{\"id\":\"pi_2\",\"status\":\"requires_payment_method\"}", MediaType.APPLICATION_JSON));

        assertThat(stripe.confirm("pi_1", CONFIG)).isEqualTo(PaymentStatus.PAID);
        assertThat(stripe.confirm("pi_2", CONFIG)).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void providerErrorsBecomeAPaymentException() {
        server.expect(requestTo("https://stripe.test/v1/payment_intents")).andRespond(withServerError());

        assertThatThrownBy(() -> stripe.start(context(), CONFIG)).isInstanceOf(PaymentException.class);
    }

    @Test
    void webhookAcceptsOnlySignedRecentEvents() throws Exception {
        String body = "{\"type\":\"payment_intent.succeeded\",\"data\":{\"object\":{\"id\":\"pi_9\"}}}";
        long t = NOW.getEpochSecond();

        assertThat(stripe.paidByWebhook(Map.of("stripe-signature", sign(t, body, "whsec_1")), body, CONFIG))
                .contains("pi_9");
        assertThat(stripe.paidByWebhook(Map.of("stripe-signature", sign(t, body, "altro")), body, CONFIG))
                .isEmpty();
        assertThat(stripe.paidByWebhook(Map.of("stripe-signature", sign(t - 600, body, "whsec_1")), body, CONFIG))
                .isEmpty();
        assertThat(stripe.paidByWebhook(Map.of(), body, CONFIG)).isEmpty();
        String other = "{\"type\":\"payment_intent.created\",\"data\":{\"object\":{\"id\":\"pi_9\"}}}";
        assertThat(stripe.paidByWebhook(Map.of("stripe-signature", sign(t, other, "whsec_1")), other, CONFIG))
                .isEmpty();
    }

    static String sign(long timestamp, String body, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String v1 = HexFormat.of().formatHex(mac.doFinal((timestamp + "." + body).getBytes(StandardCharsets.UTF_8)));
        return "t=" + timestamp + ",v1=" + v1;
    }

    private static PaymentContext context() {
        return new PaymentContext(
                "W-00001",
                new BigDecimal("45.90"),
                "EUR",
                "Moda S.r.l.",
                "tok",
                "https://shop.example/shop/order/tok",
                "anna@example.com");
    }
}
