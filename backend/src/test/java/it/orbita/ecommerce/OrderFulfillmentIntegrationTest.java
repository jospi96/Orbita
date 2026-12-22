package it.orbita.ecommerce;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.customer.model.ContactChannel;
import it.orbita.ecommerce.event.OrderPaid;
import it.orbita.ecommerce.event.OrderPlaced;
import it.orbita.ecommerce.event.OrderRefunded;
import it.orbita.ecommerce.event.OrderShipped;
import it.orbita.ecommerce.event.ShopMessageRequested;
import it.orbita.inventory.model.SerialStatus;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.support.ShopScenario;
import it.orbita.tenant.service.TenantService;

import static it.orbita.support.ShopScenario.ADMIN;
import static it.orbita.support.ShopScenario.SHOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Evasione, resi, rimborsi, stati dell'azienda e avvisi attraverso le API vere. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
@Import(CheckoutIntegrationTest.MovableClockConfig.class)
class OrderFulfillmentIntegrationTest {

    /** Rimborsi chiesti al finto Stripe: corpo e chiave di idempotenza. */
    private static final List<String> REFUNDS = new CopyOnWriteArrayList<>();

    private static final HttpServer STRIPE = fakeStripe();

    @DynamicPropertySource
    static void stripe(DynamicPropertyRegistry registry) {
        registry.add(
                "orbita.payments.stripe.base-url",
                () -> "http://localhost:" + STRIPE.getAddress().getPort());
    }

    @AfterAll
    static void stopStripe() {
        STRIPE.stop(0);
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    CheckoutIntegrationTest.MovableClock clock;

    @Autowired
    TenantService tenants;

    @Autowired
    WarehouseService warehouses;

    @Autowired
    StockService stock;

    @Autowired
    ApplicationEvents events;

    private ShopScenario shop;

    @BeforeEach
    void createShop() throws Exception {
        REFUNDS.clear();
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 10, List.of());
    }

    @Test
    void anOrderGoesFromPaymentToDeliveryWithTrackingAndNotices() throws Exception {
        JsonNode order = shop.paidOrder("anna@example.com", 2, "");
        String id = order.get("id").asString();
        String url = ADMIN + "/orders/" + id;

        shop.staff(get(ADMIN + "/picking-list"), "")
                .andExpect(jsonPath("$.orders[0]").value("W-00001"))
                .andExpect(jsonPath("$.warehouses[0].name").value("Centrale"))
                .andExpect(jsonPath("$.warehouses[0].lines[0].quantity").value(2));
        shop.staff(post(url + "/steps"), "{\"step\":\"DELIVERED\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SHOP_ORDER_STATE"));
        shop.staff(post(url + "/steps"), "{\"step\":\"START_PROCESSING\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("PROCESSING"));
        shop.staff(post(url + "/shipments"), """
                        {"carrier":"BRT","trackingNumber":"T123","trackingUrl":"javascript:alert(1)"}
                        """).andExpect(status().isBadRequest());
        shop.staff(post(url + "/shipments"), """
                        {"carrier":"BRT","trackingNumber":"T123","trackingUrl":"https://brt.example/T123"}
                        """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("SHIPPED"));
        shop.staff(post(url + "/shipments"), "{\"trackingNumber\":\"T124\"}")
                .andExpect(jsonPath("$.order.parcels", hasSize(2)));
        shop.customer(get(SHOP + "/orders/" + order.get("token").asString()), "")
                .andExpect(jsonPath("$.parcels[0].trackingNumber").value("T123"));
        shop.staff(post(url + "/notes"), "{\"note\":\"Fragile\"}").andExpect(status().isOk());
        shop.staff(post(url + "/steps"), "{\"step\":\"DELIVERED\"}")
                .andExpect(jsonPath("$.order.status").value("DELIVERED"))
                .andExpect(jsonPath("$.history[-1].description").value("Consegnato"))
                .andExpect(jsonPath("$.history[-2].description").value("Fragile"));

        assertThat(events.stream(OrderShipped.class)).hasSize(1);
        assertThat(events.stream(ShopMessageRequested.class).map(ShopMessageRequested::subject))
                .containsExactly(
                        "Abbiamo ricevuto il tuo ordine W-00001",
                        "Pagamento ricevuto per l'ordine W-00001",
                        "Il tuo ordine W-00001 è partito",
                        "Il tuo ordine W-00001 è partito");
        assertThat(events.stream(ShopMessageRequested.class))
                .allMatch(message -> message.tenantId().equals(shop.tenant));
        assertThat(events.stream(OrderPlaced.class))
                .allMatch(placed -> placed.tenantId().equals(shop.tenant));
        assertThat(events.stream(ShopMessageRequested.class).skip(2).findFirst())
                .get()
                .satisfies(message -> {
                    assertThat(message.channels()).containsExactly(ContactChannel.EMAIL);
                    assertThat(message.body())
                            .contains("Ciao Anna", "Corriere: BRT", "T123", "https://" + shop.domain + "/shop/order/");
                });
    }

    @Test
    void cashOnDeliveryIsCollectedWhenDelivered() throws Exception {
        JsonNode order = shop.order("anna@example.com", 1, "PAYMENT_CASH_ON_DELIVERY");
        String url = ADMIN + "/orders/" + order.get("id").asString();
        shop.staff(get(url + "/management"), "")
                .andExpect(jsonPath("$.awaitingCollection").value(true))
                .andExpect(jsonPath("$.refundable").value(0));
        shop.staff(post(url + "/shipments"), "{}").andExpect(status().isOk());
        shop.staff(post(url + "/steps"), "{\"step\":\"DELIVERED\",\"paymentReceived\":true}")
                .andExpect(jsonPath("$.order.status").value("DELIVERED"))
                .andExpect(jsonPath("$.awaitingCollection").value(false))
                .andExpect(jsonPath("$.refundable").value(25.90));
        assertThat(events.stream(OrderPaid.class)).hasSize(1);
        assertThat(available()).isEqualTo(9);
    }

    @Test
    void customStatusesLiveInsideTheirBaseStatus() throws Exception {
        UUID making = shop.id(shop.staff(post(ADMIN + "/order-statuses"), """
                        {"name":"In produzione","baseStatus":"PROCESSING","color":"#aa3300",
                         "visibleToCustomer":true,"position":1,"active":true}
                        """).andExpect(status().isCreated()));
        shop.staff(post(ADMIN + "/order-statuses"), """
                        {"name":"in produzione","baseStatus":"PAID","visibleToCustomer":true,"position":1,"active":true}
                        """).andExpect(status().isConflict());
        JsonNode order = shop.paidOrder("anna@example.com", 1, "");
        String url = ADMIN + "/orders/" + order.get("id").asString();
        shop.staff(put(url + "/custom-status"), "{\"statusId\":\"" + making + "\"}")
                .andExpect(status().isConflict());
        shop.staff(post(url + "/steps"), "{\"step\":\"START_PROCESSING\"}")
                .andExpect(jsonPath("$.customStatuses", hasSize(1)));
        shop.staff(put(url + "/custom-status"), "{\"statusId\":\"" + making + "\"}")
                .andExpect(jsonPath("$.order.statusName").value("In produzione"));
        shop.staff(delete(ADMIN + "/order-statuses/" + making), "").andExpect(status().isUnprocessableContent());
        // Cambiato lo stato base, quello dell'azienda non vale piu'.
        shop.staff(post(url + "/shipments"), "{}")
                .andExpect(jsonPath("$.order.statusName").doesNotExist());
        shop.staff(delete(ADMIN + "/order-statuses/" + making), "").andExpect(status().isNoContent());
    }

    @Test
    void aReturnIsApprovedReceivedAndRefundedThroughStripe() throws Exception {
        shop.staff(put("/api/v1/extensions/PAYMENT_STRIPE"), """
                        {"enabled":true,"settings":{"publishableKey":"pk_test_1","secretKey":"sk_test_1"}}
                        """).andExpect(status().isOk());
        JsonNode order = shop.order("anna@example.com", 3, "PAYMENT_STRIPE");
        String token = order.get("token").asString();
        shop.customer(post(SHOP + "/orders/" + token + "/payment/confirm"), "")
                .andExpect(jsonPath("$.status").value("PAID"));
        String url = ADMIN + "/orders/" + order.get("id").asString();
        String returnsUrl = SHOP + "/orders/" + token + "/returns";
        shop.customer(get(returnsUrl), "").andExpect(jsonPath("$.allowed").value(false));
        shop.staff(post(url + "/shipments"), "{}").andExpect(status().isOk());
        shop.staff(post(url + "/steps"), "{\"step\":\"DELIVERED\"}").andExpect(status().isOk());

        shop.customer(post(returnsUrl), returnOf(4)).andExpect(status().isUnprocessableContent());
        JsonNode options = shop.read(shop.customer(post(returnsUrl), returnOf(2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].quantity").value(1))
                .andExpect(jsonPath("$.returns[0].status").value("REQUESTED")));
        shop.customer(post(returnsUrl), returnOf(2)).andExpect(status().isUnprocessableContent());
        String item =
                ADMIN + "/returns/" + options.get("returns").get(0).get("id").asString();
        shop.staff(post(item + "/refund"), "{\"amount\":10}").andExpect(status().isConflict());
        shop.staff(post(item + "/decision"), "{\"approved\":true,\"note\":\"Usa la scatola originale\"}")
                .andExpect(jsonPath("$.status").value("APPROVED"));
        // Due pezzi rientrano, uno solo e' ancora vendibile.
        shop.staff(post(item + "/receipt"), "{\"restock\":{\"0\":1}}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECEIVED"))
                .andExpect(jsonPath("$.suggestedRefund").value(40.00));
        assertThat(available()).isEqualTo(8);
        shop.staff(post(item + "/refund"), "{\"amount\":40}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"));
        assertThat(REFUNDS).containsExactly("payment_intent=pi_ok&amount=4000|orbita-refund-" + token + "-0-4000");

        shop.staff(post(url + "/refunds"), "{\"amount\":30}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_REFUND_NOT_ALLOWED"));
        shop.staff(post(url + "/refunds"), "{\"amount\":25.90,\"reason\":\"Gesto commerciale\"}")
                .andExpect(jsonPath("$.order.status").value("REFUNDED"))
                .andExpect(jsonPath("$.refunds", hasSize(2)))
                .andExpect(jsonPath("$.refunds[1].providerReference").value("re_1"));
        assertThat(events.stream(OrderRefunded.class)).hasSize(2);
    }

    @Test
    void returnsStopAfterTheConfiguredDays() throws Exception {
        shop.staff(put(ADMIN + "/order-settings"), """
                        {"returnsEnabled":true,"returnDays":30,"refundShipping":true,"accountsEnabled":true,
                         "notifyEmail":true,"notifySms":true,"notifyWhatsapp":false}
                        """).andExpect(status().isOk());
        JsonNode order = shop.paidOrder("anna@example.com", 1, "");
        String url = ADMIN + "/orders/" + order.get("id").asString();
        shop.staff(post(url + "/shipments"), "{}").andExpect(status().isOk());
        shop.staff(post(url + "/steps"), "{\"step\":\"DELIVERED\"}").andExpect(status().isOk());
        String returnsUrl = SHOP + "/orders/" + order.get("token").asString() + "/returns";

        clock.advance(Duration.ofDays(29));
        shop.customer(get(returnsUrl), "").andExpect(jsonPath("$.allowed").value(true));
        clock.advance(Duration.ofDays(2));
        shop.customer(post(returnsUrl), returnOf(1))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_RETURN_NOT_ALLOWED"));
        assertThat(events.stream(ShopMessageRequested.class).findFirst())
                .get()
                .satisfies(m ->
                        assertThat(m.channels()).containsExactlyInAnyOrder(ContactChannel.EMAIL, ContactChannel.SMS));
    }

    @Test
    void cancellingAPaidOrderPutsTheGoodsBackAndRefunds() throws Exception {
        JsonNode order = shop.paidOrder("anna@example.com", 4, "");
        assertThat(available()).isEqualTo(6);
        String url = ADMIN + "/orders/" + order.get("id").asString();
        shop.staff(post(url + "/cancel"), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.refundedTotal").value(85.90));
        assertThat(available()).isEqualTo(10);
        shop.staff(get(url + "/management"), "")
                .andExpect(jsonPath("$.automaticRefund").value(false))
                .andExpect(jsonPath("$.refunds[0].amount").value(85.90))
                .andExpect(jsonPath("$.refundable").value(0));
    }

    @Test
    void whoPreparesTheOrderChoosesTheSerialNumber() throws Exception {
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 3, List.of("S1", "S2", "S3"));
        JsonNode order = shop.paidOrder("anna@example.com", 1, "");
        String url = ADMIN + "/orders/" + order.get("id").asString();
        shop.staff(get(url + "/management"), "")
                .andExpect(jsonPath("$.serials[0].serial").value("S1"))
                .andExpect(jsonPath("$.serials[0].alternatives", hasSize(2)));
        shop.staff(
                        put(url + "/serials"),
                        "{\"variantId\":\"%s\",\"current\":\"S1\",\"replacement\":\"S3\"}".formatted(shop.tshirt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serials[0].serial").value("S3"));
        shop.staff(
                        put(url + "/serials"),
                        "{\"variantId\":\"%s\",\"current\":\"S1\",\"replacement\":\"S2\"}".formatted(shop.tshirt))
                .andExpect(status().is4xxClientError());
        shop.staff(get(ADMIN + "/picking-list").param("orderId", order.get("id").asString()), "")
                .andExpect(jsonPath("$.warehouses[0].lines[0].serials[0]").value("S3"));
        // Annullato l'ordine, il pezzo scelto torna in magazzino.
        shop.staff(post(url + "/cancel"), "").andExpect(status().isOk());
        assertThat(available()).isEqualTo(3);
        shop.inTenant(() -> {
            assertThat(stock.serials(shop.tshirt)).allMatch(s -> s.status() == SerialStatus.IN_STOCK);
            return null;
        });
    }

    private static String returnOf(int quantity) {
        return "{\"reason\":\"Taglia sbagliata\",\"lines\":[{\"orderLine\":0,\"quantity\":" + quantity + "}]}";
    }

    private int available() {
        return shop.inTenant(
                () -> stock.availability(List.of(shop.tshirt)).getFirst().available());
    }

    private static HttpServer fakeStripe() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext(
                    "/v1/payment_intents",
                    exchange -> answer(
                            exchange,
                            "{\"id\":\"pi_ok\",\"client_secret\":\"pi_ok_secret\",\"status\":\"succeeded\"}"));
            server.createContext("/v1/refunds", exchange -> {
                REFUNDS.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8) + "|"
                        + exchange.getRequestHeaders().getFirst("Idempotency-Key"));
                answer(exchange, "{\"id\":\"re_1\",\"status\":\"succeeded\"}");
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void answer(HttpExchange exchange, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
