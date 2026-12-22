package it.orbita.ecommerce;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.ecommerce.event.OrderPaid;
import it.orbita.ecommerce.payment.StripePaymentTestSupport;
import it.orbita.ecommerce.service.OrderAdminService;
import it.orbita.inventory.dto.MovementRequest;
import it.orbita.inventory.dto.WarehouseRequest;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.support.MovableClock;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sconti (regole automatiche e codici) e pagamento con Stripe attraverso le API vere. Stripe e'
 * sostituito da un piccolo server HTTP locale che risponde come le sue API.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
@Import(MovableClock.Config.class)
class DiscountAndOnlinePaymentIntegrationTest {

    private static final String CATALOG = "/api/v1/catalog";
    private static final String ADMIN = "/api/v1/shop-admin";
    private static final String SHOP = "/api/v1/shop";
    private static final String WEBHOOK_SECRET = "whsec_test";

    /** Stato dei PaymentIntent del finto Stripe, per id. */
    private static final Map<String, String> INTENTS = new ConcurrentHashMap<>();

    private static final AtomicInteger NEXT_INTENT = new AtomicInteger();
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
    MovableClock clock;

    @Autowired
    TenantService tenants;

    @Autowired
    WarehouseService warehouses;

    @Autowired
    StockService stock;

    @Autowired
    OrderAdminService orderAdmin;

    @Autowired
    ApplicationEvents events;

    private UUID shop;
    private RequestPostProcessor manager;
    private String domain;
    private UUID product;
    private UUID tshirt;
    private UUID standardRate;

    @BeforeEach
    void createShop() throws Exception {
        shop = tenants.create(new CreateTenantRequest(
                        "Negozio " + UUID.randomUUID(), Sector.RETAIL, Set.of(ModuleCode.ECOMMERCE)))
                .id();
        manager = TestTokens.staffOf(
                shop, "PRODUCTS_MANAGE", "STOREFRONT_MANAGE", "ORDERS_MANAGE", "DISCOUNTS_MANAGE", "EXTENSIONS_MANAGE");
        domain = "negozio-" + UUID.randomUUID() + ".example";

        call(put(CATALOG + "/settings"), "{\"defaultLanguage\":\"it\",\"languages\":[\"it\"]}")
                .andExpect(status().isOk());
        UUID storefront = id(call(post(ADMIN + "/storefronts"), """
                {"name":"Abbigliamento","active":true,"basePath":"shop","defaultLanguage":"it",
                 "languages":["it"],"defaultCurrency":"EUR","currencies":["EUR"],"companyName":"Moda S.r.l."}
                """));
        call(post(ADMIN + "/storefronts/" + storefront + "/domains"), "{\"domain\":\"" + domain + "\"}")
                .andExpect(status().isCreated());
        product = id(call(post(CATALOG + "/products"), """
                {"code":"TSHIRT","type":"PHYSICAL","vatRate":22,"price":20,
                 "translations":[{"language":"it","title":"Maglietta"}]}
                """));
        tshirt = UUID.fromString(read(call(get(CATALOG + "/products/" + product), ""))
                .get("variants")
                .get(0)
                .get("id")
                .asString());
        call(put(CATALOG + "/products/" + product + "/status"), "{\"status\":\"PUBLISHED\"}")
                .andExpect(status().isOk());
        as(() -> {
            UUID warehouse = warehouses
                    .create(new WarehouseRequest("Centrale", null, true, 1, true))
                    .id();
            stock.record(new MovementRequest(
                    MovementType.RECEIPT, warehouse, tshirt, 30, new BigDecimal("8"), null, null, null, null));
            return null;
        });
        standardRate = UUID.fromString(read(call(post(ADMIN + "/shipping-zones"), """
                                {"name":"Italia","position":1,"allOtherCountries":false,"active":true,
                                 "countries":["IT"],
                                 "rates":[{"name":"Standard","basis":"FLAT","price":5.90,"freeAbove":100,
                                           "position":1,"active":true}]}
                                """))
                .get("rates")
                .get(0)
                .get("id")
                .asString());
        call(put("/api/v1/extensions/PAYMENT_BANK_TRANSFER"), """
                        {"enabled":true,"settings":{"beneficiary":"Moda S.r.l.","iban":"IT60 X054 2811 1010 0000 0123 456"}}
                        """).andExpect(status().isOk());
        call(put("/api/v1/extensions/PAYMENT_STRIPE"), """
                        {"enabled":true,"settings":{"publishableKey":"pk_test_1","secretKey":"sk_test_1",
                         "webhookSecret":"%s"}}
                        """.formatted(WEBHOOK_SECRET))
                .andExpect(status().isOk());
    }

    @Test
    void automaticRulesAddUpAndOneCodeAppliesToTheRest() throws Exception {
        call(post(ADMIN + "/discount-rules"), """
                        {"name":"3x2 magliette","kind":"BUY_X_PAY_Y","buyQuantity":3,"payQuantity":2,
                         "productIds":["%s"],"categoryIds":[],"position":1,"active":true}
                        """.formatted(product)).andExpect(status().isCreated());
        call(post(ADMIN + "/discount-rules"), """
                        {"name":"10%% sopra 50 euro","kind":"SPEND_THRESHOLD","type":"PERCENT","amount":10,
                         "minSubtotal":50,"productIds":[],"categoryIds":[],"position":2,"active":true}
                        """).andExpect(status().isCreated());
        call(post(ADMIN + "/discount-codes"), """
                        {"code":"benvenuto","type":"AMOUNT","amount":5,"active":true}
                        """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("BENVENUTO"));

        String cart = checkout(3);
        // 60 euro: 20 di 3x2, 6 del 10%, 5 del codice; la spedizione guarda i 29 euro rimasti.
        quote(cart, "benvenuto")
                .andExpect(jsonPath("$.discounts", hasSize(3)))
                .andExpect(jsonPath("$.discounts[0].label").value("3x2 magliette"))
                .andExpect(jsonPath("$.discounts[0].amount.amount").value(20))
                .andExpect(jsonPath("$.discounts[1].amount.amount").value(6))
                .andExpect(jsonPath("$.discounts[2].label").value("Codice BENVENUTO"))
                .andExpect(jsonPath("$.discountTotal.amount").value(31))
                .andExpect(jsonPath("$.discountCode").value("BENVENUTO"))
                .andExpect(jsonPath("$.shipping.amount").value(5.90))
                .andExpect(jsonPath("$.total.amount").value(34.90))
                .andExpect(jsonPath("$.vatTotal.amount").value(6.29));
        // Un codice sbagliato nel riepilogo non blocca: lo dice e restano le regole.
        quote(cart, "NONESISTE")
                .andExpect(jsonPath("$.discountCode").doesNotExist())
                .andExpect(jsonPath("$.discountError").value("Il codice NONESISTE non esiste o non e' piu' valido"))
                .andExpect(jsonPath("$.total.amount").value(39.90));

        shop(post(SHOP + "/carts/" + cart + "/orders"), order("anna@example.com", "PAYMENT_BANK_TRANSFER", "benvenuto"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.discountCode").value("BENVENUTO"))
                .andExpect(jsonPath("$.discountTotal").value(31))
                .andExpect(jsonPath("$.total").value(34.90));
        call(get(ADMIN + "/discount-codes"), "").andExpect(jsonPath("$[0].uses").value(1));
    }

    @Test
    void codesRespectMinimumSpendAndUseLimits() throws Exception {
        call(post(ADMIN + "/discount-codes"), """
                        {"code":"UNAVOLTA","type":"PERCENT","amount":10,"minSubtotal":30,"maxUsesPerCustomer":1,
                         "active":true}
                        """).andExpect(status().isCreated());
        call(post(ADMIN + "/discount-codes"), """
                        {"code":"SPEDIZIONE","type":"FREE_SHIPPING","maxUses":1,"active":true}
                        """).andExpect(status().isCreated());

        quote(checkout(1), "UNAVOLTA")
                .andExpect(jsonPath("$.discountError").value("Il codice UNAVOLTA vale da 30.00 euro di spesa"));

        shop(
                        post(SHOP + "/carts/" + checkout(2) + "/orders"),
                        order("anna@example.com", "PAYMENT_BANK_TRANSFER", "SPEDIZIONE"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shipping").value(0))
                .andExpect(jsonPath("$.total").value(40));
        shop(
                        post(SHOP + "/carts/" + checkout(2) + "/orders"),
                        order("luca@example.com", "PAYMENT_BANK_TRANSFER", "SPEDIZIONE"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_INVALID_DISCOUNT_CODE"));

        JsonNode first = read(shop(
                        post(SHOP + "/carts/" + checkout(2) + "/orders"),
                        order("mario@example.com", "PAYMENT_BANK_TRANSFER", "unavolta"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(41.90)));
        shop(
                        post(SHOP + "/carts/" + checkout(2) + "/orders"),
                        order("Mario@Example.com", "PAYMENT_BANK_TRANSFER", "UNAVOLTA"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Hai gia' usato il codice UNAVOLTA"));
        // Un ordine annullato restituisce l'uso del codice.
        call(post(ADMIN + "/orders/" + first.get("id").asString() + "/cancel"), "")
                .andExpect(status().isOk());
        shop(
                        post(SHOP + "/carts/" + checkout(2) + "/orders"),
                        order("mario@example.com", "PAYMENT_BANK_TRANSFER", "UNAVOLTA"))
                .andExpect(status().isCreated());
    }

    @Test
    void aStripeOrderIsPaidByTheSignedWebhook() throws Exception {
        Instant start = clock.instant();
        JsonNode placed = read(shop(
                        post(SHOP + "/carts/" + checkout(2) + "/orders"),
                        order("anna@example.com", "PAYMENT_STRIPE", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.paymentDueAt")
                        .value(start.plus(Duration.ofMinutes(30)).toString()))
                .andExpect(jsonPath("$.paymentAction.provider").value("stripe"))
                .andExpect(jsonPath("$.paymentAction.publishableKey").value("pk_test_1")));
        String intent =
                placed.get("paymentAction").get("clientSecret").asString().replace("_secret", "");
        String token = placed.get("token").asString();
        // La risposta seguente non ripete i dati per pagare.
        shop(get(SHOP + "/orders/" + token), "")
                .andExpect(jsonPath("$.paymentAction").isEmpty());

        String body = "{\"type\":\"payment_intent.succeeded\",\"data\":{\"object\":{\"id\":\"" + intent + "\"}}}";
        String forged = StripePaymentTestSupport.sign(clock.instant().getEpochSecond(), body, "altro");
        webhook(body, forged);
        shop(get(SHOP + "/orders/" + token), "").andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));

        String signature = StripePaymentTestSupport.sign(clock.instant().getEpochSecond(), body, WEBHOOK_SECRET);
        webhook(body, signature);
        webhook(body, signature);
        shop(get(SHOP + "/orders/" + token), "")
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paidAt").exists());
        assertThat(events.stream(OrderPaid.class)).hasSize(1);
        // Al ritorno del cliente l'ordine e' gia' pagato: Stripe non si richiama.
        shop(post(SHOP + "/orders/" + token + "/payment/confirm"), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        assertThat(onHand()).isEqualTo(28);
    }

    @Test
    void aStripeOrderIsPaidWhenTheCustomerComesBack() throws Exception {
        JsonNode placed = read(shop(
                        post(SHOP + "/carts/" + checkout(1) + "/orders"),
                        order("anna@example.com", "PAYMENT_STRIPE", null))
                .andExpect(status().isCreated()));
        String intent =
                placed.get("paymentAction").get("clientSecret").asString().replace("_secret", "");
        String token = placed.get("token").asString();

        INTENTS.put(intent, "processing");
        shop(post(SHOP + "/orders/" + token + "/payment/confirm"), "")
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
        INTENTS.put(intent, "succeeded");
        shop(post(SHOP + "/orders/" + token + "/payment/confirm"), "")
                .andExpect(jsonPath("$.status").value("PAID"));
        assertThat(events.stream(OrderPaid.class)).hasSize(1);
    }

    @Test
    void anUnpaidStripeOrderIsCancelledAfterHalfAnHour() throws Exception {
        shop(post(SHOP + "/carts/" + checkout(2) + "/orders"), order("anna@example.com", "PAYMENT_STRIPE", null))
                .andExpect(status().isCreated());
        assertThat(available()).isEqualTo(28);
        clock.advance(Duration.ofMinutes(31));
        assertThat(orderAdmin.cancelOverdue()).isPositive();
        assertThat(available()).isEqualTo(30);
    }

    @Test
    void theReturnPageMustBeOnTheShopDomain() throws Exception {
        shop(
                        post(SHOP + "/carts/" + checkout(1) + "/orders"),
                        order("anna@example.com", "PAYMENT_STRIPE", null)
                                .replace("https://" + domain, "https://altro.example"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_INVALID_RETURN_URL"));
    }

    // --- supporto ------------------------------------------------------------------------------

    private static HttpServer fakeStripe() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/v1/payment_intents", DiscountAndOnlinePaymentIntegrationTest::stripeIntent);
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void stripeIntent(HttpExchange exchange) throws IOException {
        String response;
        if (exchange.getRequestMethod().equals("POST")) {
            String id = "pi_" + NEXT_INTENT.incrementAndGet();
            INTENTS.put(id, "requires_payment_method");
            response = "{\"id\":\"" + id + "\",\"client_secret\":\"" + id + "_secret\"}";
        } else {
            String path = exchange.getRequestURI().getPath();
            String id = path.substring(path.lastIndexOf('/') + 1);
            response = "{\"id\":\"" + id + "\",\"status\":\"" + INTENTS.getOrDefault(id, "canceled") + "\"}";
        }
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private void webhook(String body, String signature) throws Exception {
        mvc.perform(post(SHOP + "/payments/PAYMENT_STRIPE/webhook")
                        .header("X-Shop-Domain", domain)
                        .header("Stripe-Signature", signature)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }

    private String order(String email, String paymentMethod, String code) {
        return """
                {"email":"%s","firstName":"Anna","lastName":"Rossi","deliveryMethod":"SHIPPING",
                 "shippingAddress":{"line":"Via Po 1","postalCode":"10100","city":"Torino","country":"IT"},
                 "shippingRateId":"%s","paymentMethod":"%s","termsAccepted":true,
                 "returnUrl":"https://%s/shop/order/{token}"%s}
                """.formatted(
                email, standardRate, paymentMethod, domain, code == null ? "" : ",\"discountCode\":\"" + code + "\"");
    }

    private ResultActions quote(String cart, String code) throws Exception {
        return shop(post(SHOP + "/carts/" + cart + "/checkout/quote"), """
                        {"deliveryMethod":"SHIPPING","country":"IT","shippingRateId":"%s",
                         "paymentMethod":"PAYMENT_BANK_TRANSFER","discountCode":"%s"}
                        """.formatted(standardRate, code))
                .andExpect(status().isOk());
    }

    /** Carrello con {@code quantity} magliette e checkout aperto. */
    private String checkout(int quantity) throws Exception {
        String token = read(shop(post(SHOP + "/carts"), "{}").andExpect(status().isCreated()))
                .get("token")
                .asString();
        shop(put(SHOP + "/carts/" + token + "/lines/" + tshirt), "{\"quantity\":" + quantity + "}")
                .andExpect(status().isOk());
        shop(post(SHOP + "/carts/" + token + "/checkout"), "").andExpect(status().isOk());
        return token;
    }

    private int available() {
        return as(() -> stock.availability(java.util.List.of(tshirt)).getFirst().available());
    }

    private int onHand() {
        return as(() -> stock.overview("TSHIRT", 0, 10).items().getFirst().onHand());
    }

    private <T> T as(Supplier<T> action) {
        return TenantContext.callAs(shop, action);
    }

    private ResultActions shop(MockHttpServletRequestBuilder request, String body) throws Exception {
        if (!body.isEmpty()) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request.header("X-Shop-Domain", domain));
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String body) throws Exception {
        if (!body.isEmpty()) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request.with(manager));
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private UUID id(ResultActions result) throws Exception {
        return UUID.fromString(read(result).get("id").asString());
    }
}
