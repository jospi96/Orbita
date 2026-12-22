package it.orbita.ecommerce.payment;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PayPalPaymentTest {

    private static final Map<String, String> CONFIG = Map.of("clientId", "id", "clientSecret", "secret");
    private static final String SANDBOX = PayPalPayment.SANDBOX;

    private MockRestServiceServer server;
    private PayPalPayment paypal;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        paypal = new PayPalPayment(builder, "", JsonMapper.builder().build());
    }

    @Test
    void startCreatesAnOrderAndReturnsTheApprovalLink() {
        expectToken();
        server.expect(requestTo(SANDBOX + "/v2/checkout/orders"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer A21"))
                .andExpect(jsonPath("$.purchase_units[0].amount.value").value("45.90"))
                .andExpect(jsonPath("$.payment_source.paypal.experience_context.return_url")
                        .value("https://shop.example/shop/order/tok"))
                .andRespond(withSuccess("""
                        {"id":"5O1","status":"PAYER_ACTION_REQUIRED",
                         "links":[{"rel":"self","href":"https://x"},
                                  {"rel":"payer-action","href":"https://www.sandbox.paypal.com/checkoutnow?token=5O1"}]}
                        """, MediaType.APPLICATION_JSON));

        PaymentStart start = paypal.start(context("https://shop.example/shop/order/tok"), CONFIG);

        assertThat(start.reference()).isEqualTo("5O1");
        assertThat(start.action())
                .containsEntry("provider", "paypal")
                .containsEntry("redirectUrl", "https://www.sandbox.paypal.com/checkoutnow?token=5O1");
        server.verify();
    }

    @Test
    void confirmCapturesAnApprovedOrder() {
        expectToken();
        server.expect(requestTo(SANDBOX + "/v2/checkout/orders/5O1"))
                .andRespond(withSuccess("{\"id\":\"5O1\",\"status\":\"APPROVED\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(SANDBOX + "/v2/checkout/orders/5O1/capture"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"id\":\"5O1\",\"status\":\"COMPLETED\"}", MediaType.APPLICATION_JSON));

        assertThat(paypal.confirm("5O1", CONFIG)).isEqualTo(PaymentStatus.PAID);
        server.verify();
    }

    @Test
    void anOrderNotYetApprovedStaysPending() {
        expectToken();
        server.expect(requestTo(SANDBOX + "/v2/checkout/orders/5O1"))
                .andRespond(withSuccess(
                        "{\"id\":\"5O1\",\"status\":\"PAYER_ACTION_REQUIRED\"}", MediaType.APPLICATION_JSON));

        assertThat(paypal.confirm("5O1", CONFIG)).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void refundsTheCaptureOfTheOrder() {
        expectToken();
        server.expect(requestTo(SANDBOX + "/v2/checkout/orders/5O1"))
                .andRespond(withSuccess("""
                        {"id":"5O1","status":"COMPLETED",
                         "purchase_units":[{"payments":{"captures":[{"id":"3C6"}]}}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(SANDBOX + "/v2/payments/captures/3C6/refund"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("PayPal-Request-Id", "chiave"))
                .andExpect(jsonPath("$.amount.value").value("12.50"))
                .andExpect(jsonPath("$.amount.currency_code").value("EUR"))
                .andRespond(withSuccess("{\"id\":\"1JU\",\"status\":\"COMPLETED\"}", MediaType.APPLICATION_JSON));

        String reference = paypal.refund(new PaymentRefund("5O1", new BigDecimal("12.5"), "EUR", "chiave"), CONFIG);

        assertThat(reference).isEqualTo("1JU");
        server.verify();
    }

    @Test
    void theReturnUrlIsRequired() {
        assertThatThrownBy(() -> paypal.start(context(null), CONFIG)).isInstanceOf(PaymentException.class);
    }

    private void expectToken() {
        server.expect(requestTo(SANDBOX + "/v1/oauth2/token"))
                .andExpect(header("Authorization", "Basic aWQ6c2VjcmV0"))
                .andRespond(withSuccess("{\"access_token\":\"A21\"}", MediaType.APPLICATION_JSON));
    }

    private static PaymentContext context(String returnUrl) {
        return new PaymentContext(
                "W-00001", new BigDecimal("45.9"), "EUR", "Moda S.r.l.", "tok", returnUrl, "anna@example.com");
    }
}
