package it.orbita.integration;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.integration.service.WebhookDispatchService;
import it.orbita.integration.util.Secrets;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.support.MovableClock;
import it.orbita.support.ShopScenario;
import it.orbita.support.TestTokens;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API pubblica con le chiavi e webhook firmati, dalle schermate del gestionale al server dell'azienda. */
@SpringBootTest(
        properties = {
            "orbita.webhooks.allow-private-hosts=true",
            "orbita.public-api.requests-per-minute=25",
        })
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(MovableClock.Config.class)
class IntegrationApiTest {

    private static final String ADMIN = "/api/v1/integrations";
    private static final String API = "/api/public/v1";

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    TenantService tenants;

    @Autowired
    WarehouseService warehouses;

    @Autowired
    StockService stock;

    @Autowired
    WebhookDispatchService dispatch;

    @Autowired
    MovableClock clock;

    private ShopScenario shop;

    /** Messaggi arrivati al server dell'azienda. */
    private record Received(String event, String signature, String body) {}

    private final List<Received> received = new CopyOnWriteArrayList<>();
    private final AtomicInteger answer = new AtomicInteger(200);
    private HttpServer server;

    @BeforeEach
    void openShop() throws Exception {
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 30, List.of());
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(new Received(
                    exchange.getRequestHeaders().getFirst("X-Orbita-Event"),
                    exchange.getRequestHeaders().getFirst("X-Orbita-Signature"),
                    body));
            exchange.sendResponseHeaders(answer.get(), -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void isClosedUntilTheCompanyOpensIt() throws Exception {
        String key = key("PRODUCTS_READ");
        mvc.perform(get(API + "/products")).andExpect(status().isUnauthorized());
        call(get(API + "/products"), "orb_inventata", "").andExpect(status().isUnauthorized());
        call(get(API + "/products"), key, "")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INTEGRATION_API_DISABLED"));

        enable(true, false);
        call(get(API + "/products"), key, "").andExpect(status().isOk());
        // La chiave non apre le API del gestionale, e un utente del gestionale non entra in quella pubblica.
        call(get("/api/v1/integrations/settings"), key, "").andExpect(status().isUnauthorized());
        shop.staff(get(API + "/products"), "").andExpect(status().isUnauthorized());
    }

    @Test
    void readsAndWritesOnlyWithTheRightScopes() throws Exception {
        enable(true, false);
        String reader = key("PRODUCTS_READ", "STOCK_READ", "ORDERS_READ");
        String writer = key("PRODUCTS_WRITE", "STOCK_WRITE", "ORDERS_WRITE");
        call(get(API + "/products?q=TSHIRT"), reader, "")
                .andExpect(jsonPath("$.items[0].code").value("TSHIRT"));
        call(get(API + "/products/" + shop.product), reader, "")
                .andExpect(jsonPath("$.variants[0].id").value(shop.tshirt.toString()))
                .andExpect(jsonPath("$.texts[0].title").value("Maglietta"));

        String variant = API + "/variants/" + shop.tshirt;
        call(patch(variant), reader, "{\"price\":18.5}").andExpect(status().isForbidden());
        call(patch(variant), writer, "{\"price\":18.5}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(18.5))
                .andExpect(jsonPath("$.active").value(true));
        call(patch(variant), writer, "{\"price\":-1}").andExpect(status().isBadRequest());

        call(put(API + "/stock/" + shop.tshirt), writer, "{\"warehouseId\":\"" + shop.warehouse + "\",\"onHand\":12}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableOnline").value(12));
        call(get(API + "/stock?q=TSHIRT"), reader, "")
                .andExpect(jsonPath("$.items[0].onHand").value(12));
        call(get(API + "/warehouses"), reader, "")
                .andExpect(jsonPath("$[0].name").value("Centrale"));

        JsonNode order = shop.paidOrder("anna@example.com", 2, "");
        String path = API + "/orders/" + order.get("id").asString();
        call(get(API + "/orders?status=PAID"), reader, "")
                .andExpect(jsonPath("$.total").value(1));
        String detail = call(get(path), reader, "")
                .andExpect(jsonPath("$.customer.email").value("anna@example.com"))
                .andExpect(jsonPath("$.lines[0].quantity").value(2))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(detail).doesNotContain(order.get("token").asString());
        call(post(path + "/shipments"), writer, "{\"carrier\":\"BRT\",\"trackingNumber\":\"123\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHIPPED"));
    }

    @Test
    void aKeyStopsWhenRevokedExpiredOrUsedTooMuch() throws Exception {
        enable(true, false);
        JsonNode created = shop.read(shop.staff(
                post(ADMIN + "/api-keys"), """
                {"name":"Gestionale","scopes":["PRODUCTS_READ"],"expiresAt":"%s"}
                """.formatted(clock.instant().plus(Duration.ofDays(1)))));
        String secret = created.get("secret").asString();
        for (int i = 0; i < 25; i++) {
            call(get(API + "/products"), secret, "").andExpect(status().isOk());
        }
        call(get(API + "/products"), secret, "")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        shop.staff(get(ADMIN + "/api-keys"), "")
                .andExpect(jsonPath("$[0].lastUsedAt").isNotEmpty())
                .andExpect(jsonPath("$[0].secret").doesNotExist());
        clock.advance(Duration.ofDays(2));
        call(get(API + "/products"), secret, "").andExpect(status().isUnauthorized());

        String other = key("PRODUCTS_READ");
        String id = shop.read(shop.staff(get(ADMIN + "/api-keys"), ""))
                .get(0)
                .get("id")
                .asString();
        shop.staff(post(ADMIN + "/api-keys/" + id + "/revoke"), "").andExpect(status().isOk());
        call(get(API + "/products"), other, "").andExpect(status().isUnauthorized());
    }

    @Test
    void aKeySeesOnlyItsOwnCompany() throws Exception {
        enable(true, false);
        String key = key("PRODUCTS_READ", "ORDERS_READ");
        ShopScenario neighbour = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 5, List.of());
        JsonNode order = neighbour.paidOrder("vicino@example.com", 1, "");
        call(get(API + "/orders"), key, "").andExpect(jsonPath("$.total").value(0));
        call(get(API + "/orders/" + order.get("id").asString()), key, "").andExpect(status().isNotFound());
        call(get(API + "/products/" + neighbour.product), key, "").andExpect(status().isNotFound());
    }

    @Test
    void tellsOtherProgramsWhatHappensWithASignedMessage() throws Exception {
        enable(false, true);
        JsonNode webhook = webhook("ORDER_PAID", "STOCK_CHANGED");
        shop.paidOrder("anna@example.com", 2, "");

        await().untilAsserted(() -> {
            dispatch.deliverDue();
            assertThat(received).extracting(Received::event).contains("order.paid", "stock.changed");
        });
        Received paid = received.stream()
                .filter(message -> message.event().equals("order.paid"))
                .findFirst()
                .orElseThrow();
        String time = paid.signature().substring(2, paid.signature().indexOf(','));
        assertThat(paid.signature())
                .isEqualTo("t=" + time + ",v1="
                        + Secrets.hmacSha256(webhook.get("secret").asString(), time + "." + paid.body()));
        JsonNode message = json.readTree(paid.body());
        assertThat(message.get("type").asString()).isEqualTo("order.paid");
        assertThat(message.get("data").get("status").asString()).isEqualTo("PAID");
        assertThat(received).extracting(Received::event).doesNotContain("order.placed");
    }

    @Test
    void triesAgainWhenTheServerIsDownAndCanBeResentByHand() throws Exception {
        enable(false, true);
        String id = webhook("PRODUCT_CHANGED").get("id").asString();
        String deliveries = ADMIN + "/webhooks/" + id + "/deliveries";
        answer.set(503);
        shop.staff(post(ADMIN + "/webhooks/" + id + "/test"), "").andExpect(status().isOk());
        dispatch.deliverDue();
        shop.staff(get(deliveries), "")
                .andExpect(jsonPath("$.items[0].status").value("PENDING"))
                .andExpect(jsonPath("$.items[0].attempts").value(1))
                .andExpect(jsonPath("$.items[0].responseCode").value(503));
        dispatch.deliverDue();
        assertThat(received).hasSize(1);
        for (int i = 0; i < 6; i++) {
            clock.advance(Duration.ofHours(25));
            dispatch.deliverDue();
        }
        assertThat(received).hasSize(7);
        String delivery = shop.read(shop.staff(get(deliveries), "")
                        .andExpect(jsonPath("$.items[0].status").value("FAILED")))
                .get("items")
                .get(0)
                .get("id")
                .asString();
        answer.set(204);
        shop.staff(post(ADMIN + "/deliveries/" + delivery + "/retry"), "").andExpect(status().isOk());
        dispatch.deliverDue();
        shop.staff(get(deliveries), "")
                .andExpect(jsonPath("$.items[0].status").value("DELIVERED"))
                .andExpect(jsonPath("$.items[0].error").isEmpty());
        // Lo stesso messaggio, con lo stesso id.
        assertThat(received)
                .extracting(Received::body)
                .containsOnly(received.getFirst().body());

        clock.advance(Duration.ofDays(40));
        dispatch.purge();
        shop.staff(get(deliveries), "").andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void writesNothingWhileWebhooksAreOff() throws Exception {
        String id = webhook("PRODUCT_CHANGED").get("id").asString();
        shop.inTenant(() -> {
            dispatch.productChanged(shop.tenant, shop.product);
            return null;
        });
        shop.staff(get(ADMIN + "/webhooks/" + id + "/deliveries"), "")
                .andExpect(jsonPath("$.total").value(0));
        mvc.perform(get(ADMIN + "/webhooks").with(TestTokens.staffOf(shop.tenant, "PRODUCTS_MANAGE")))
                .andExpect(status().isForbidden());
    }

    private void enable(boolean api, boolean webhooks) throws Exception {
        shop.staff(put(ADMIN + "/settings"), "{\"apiEnabled\":" + api + ",\"webhooksEnabled\":" + webhooks + "}")
                .andExpect(status().isOk());
    }

    private String key(String... scopes) throws Exception {
        String list = json.writeValueAsString(scopes);
        return shop.read(shop.staff(post(ADMIN + "/api-keys"), "{\"name\":\"Gestionale\",\"scopes\":" + list + "}")
                        .andExpect(status().isCreated()))
                .get("secret")
                .asString();
    }

    private JsonNode webhook(String... events) throws Exception {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/orbita";
        return shop.read(shop.staff(post(ADMIN + "/webhooks"), """
                {"url":"%s","events":%s,"active":true}
                """.formatted(url, json.writeValueAsString(events)))
                .andExpect(status().isCreated()));
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String key, String body) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
