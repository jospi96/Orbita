package it.orbita.ecommerce;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.ecommerce.event.OrderCancelled;
import it.orbita.ecommerce.event.OrderPaid;
import it.orbita.ecommerce.event.OrderPlaced;
import it.orbita.ecommerce.service.OrderAdminService;
import it.orbita.inventory.dto.InventorySettingsRequest;
import it.orbita.inventory.dto.MovementRequest;
import it.orbita.inventory.dto.WarehouseRequest;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.service.InventorySettingsService;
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
 * Checkout dell'ospite attraverso le API vere: prenotazione a tempo, spedizioni a zone, ritiro in
 * sede, bonifico con annullo automatico e pagamento alla consegna.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
@Import(MovableClock.Config.class)
class CheckoutIntegrationTest {

    private static final String CATALOG = "/api/v1/catalog";
    private static final String ADMIN = "/api/v1/shop-admin";
    private static final String SHOP = "/api/v1/shop";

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
    InventorySettingsService inventorySettings;

    @Autowired
    OrderAdminService orderAdmin;

    @Autowired
    ApplicationEvents events;

    private UUID shop;
    private RequestPostProcessor manager;
    private String domain;
    private UUID main;
    private UUID second;
    private UUID tshirt;
    private UUID standardRate;
    private UUID expressRate;
    private UUID pickupPoint;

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

        // Maglietta da 20 euro e 300 grammi: 2 pezzi nel magazzino principale, 5 nel secondo.
        UUID product = id(call(post(CATALOG + "/products"), """
                {"code":"TSHIRT","type":"PHYSICAL","vatRate":22,"price":20,
                 "translations":[{"language":"it","title":"Maglietta"}]}
                """));
        tshirt = UUID.fromString(
                json.readTree(mvc.perform(get(CATALOG + "/products/" + product).with(manager))
                                .andReturn()
                                .getResponse()
                                .getContentAsString())
                        .get("variants")
                        .get(0)
                        .get("id")
                        .asString());
        call(put(CATALOG + "/products/" + product + "/variants/" + tshirt), """
                {"code":"TSHIRT","price":20,"active":true,"weightGrams":300}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weightGrams").value(300));
        call(put(CATALOG + "/products/" + product + "/status"), "{\"status\":\"PUBLISHED\"}")
                .andExpect(status().isOk());
        as(() -> {
            main = warehouses
                    .create(new WarehouseRequest("Centrale", null, true, 1, true))
                    .id();
            second = warehouses
                    .create(new WarehouseRequest("Negozio Milano", "Via Roma 1, Milano", true, 2, true))
                    .id();
            receive(main, 2);
            receive(second, 5);
            return null;
        });

        JsonNode zone = json.readTree(call(post(ADMIN + "/shipping-zones"), """
                        {"name":"Italia","position":1,"allOtherCountries":false,"active":true,"countries":["IT","SM"],
                         "rates":[
                           {"name":"Standard","basis":"FLAT","price":5.90,"freeAbove":100,"position":1,"active":true},
                           {"name":"Express","basis":"WEIGHT","minValue":0,"maxValue":1000,"price":9.90,
                            "position":2,"active":true}]}
                        """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.countries", hasSize(2)))
                .andReturn()
                .getResponse()
                .getContentAsString());
        standardRate = UUID.fromString(zone.get("rates").get(0).get("id").asString());
        expressRate = UUID.fromString(zone.get("rates").get(1).get("id").asString());
        pickupPoint = id(call(post(ADMIN + "/pickup-points"), """
                        {"warehouseId":"%s","name":"Ritiro Milano","address":"Via Roma 1, Milano",
                         "openingHours":"Lun-Sab 9-19","fee":0,"position":1,"active":true}
                        """.formatted(second))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.warehouseName").value("Negozio Milano")));
        call(put("/api/v1/extensions/PAYMENT_BANK_TRANSFER"), """
                        {"enabled":true,"settings":{"beneficiary":"Moda S.r.l.","iban":"IT60 X054 2811 1010 0000 0123 456"}}
                        """).andExpect(status().isOk());
        call(put("/api/v1/extensions/PAYMENT_CASH_ON_DELIVERY"), "{\"enabled\":true,\"settings\":{\"fee\":\"2,00\"}}")
                .andExpect(status().isOk());
    }

    @Test
    void bankTransferKeepsTheGoodsUntilThePaymentArrives() throws Exception {
        String cart = cartWith(2);
        Instant start = clock.instant();
        shop(post(SHOP + "/carts/" + cart + "/checkout"), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresAt")
                        .value(start.plus(Duration.ofMinutes(15)).toString()))
                .andExpect(jsonPath("$.needsDelivery").value(true))
                .andExpect(jsonPath("$.countries[0]").value("IT"))
                .andExpect(jsonPath("$.pickupPoints[0].name").value("Ritiro Milano"))
                .andExpect(jsonPath("$.paymentMethods", hasSize(2)));
        assertThat(available()).isEqualTo(5);

        // Il riepilogo propone le tariffe valide e usa la piu' economica.
        shop(post(SHOP + "/carts/" + cart + "/checkout/quote"), """
                        {"deliveryMethod":"SHIPPING","country":"IT","paymentMethod":"PAYMENT_BANK_TRANSFER"}
                        """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shippingOptions", hasSize(2)))
                .andExpect(jsonPath("$.shippingRateId").value(standardRate.toString()))
                .andExpect(jsonPath("$.shipping.amount").value(5.90))
                .andExpect(jsonPath("$.total.amount").value(45.90))
                // 45,90 IVA inclusa al 22%: 8,28 di IVA.
                .andExpect(jsonPath("$.vatTotal.amount").value(8.28));

        JsonNode order = placed(shop(post(SHOP + "/carts/" + cart + "/orders"), """
                        {"email":"Anna@Example.com","firstName":"Anna","lastName":"Rossi","phone":"3331234567",
                         "deliveryMethod":"SHIPPING",
                         "shippingAddress":{"line":"Via Verdi 3","postalCode":"20100","city":"Milano","province":"MI","country":"IT"},
                         "shippingRateId":"%s","paymentMethod":"PAYMENT_BANK_TRANSFER",
                         "invoice":{"name":"Anna Rossi","taxCode":"rssnna80a41f205x","sdiCode":"0000000"},
                         "termsAccepted":true}
                        """.formatted(expressRate))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number").value("W-00001"))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.email").value("anna@example.com"))
                .andExpect(jsonPath("$.shippingRateName").value("Express"))
                .andExpect(jsonPath("$.total").value(49.90))
                .andExpect(jsonPath("$.paymentDueAt")
                        .value(start.plus(Duration.ofDays(7)).toString()))
                .andExpect(jsonPath("$.paymentInfo.iban").value("IT60X0542811101000000123456"))
                .andExpect(jsonPath("$.paymentInfo.reference").value("Ordine W-00001"))
                .andExpect(jsonPath("$.invoice.taxCode").value("RSSNNA80A41F205X"))
                .andExpect(jsonPath("$.invoice.address.city").value("Milano")));
        assertThat(events.stream(OrderPlaced.class)).hasSize(1);

        // Il carrello e' vuoto e la merce resta prenotata anche oltre i 15 minuti.
        shop(get(SHOP + "/carts/" + cart), "").andExpect(jsonPath("$.lines", hasSize(0)));
        clock.advance(Duration.ofHours(2));
        assertThat(available()).isEqualTo(5);
        shop(get(SHOP + "/orders/" + order.get("token").asString()), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].quantity").value(2));

        call(post(ADMIN + "/orders/" + order.get("id").asString() + "/payment"), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        assertThat(events.stream(OrderPaid.class)).hasSize(1);
        assertThat(available()).isEqualTo(5);
        assertThat(onHand()).isEqualTo(5);
        call(get(ADMIN + "/orders").param("q", "rossi"), "")
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].paymentMethod").value("Bonifico bancario"));
    }

    @Test
    void anUnpaidBankTransferIsCancelledAfterTheDeadline() throws Exception {
        String cart = cartWith(3);
        shop(post(SHOP + "/carts/" + cart + "/checkout"), "").andExpect(status().isOk());
        JsonNode order = placed(shop(post(SHOP + "/carts/" + cart + "/orders"), shippingOrder("PAYMENT_BANK_TRANSFER"))
                .andExpect(status().isCreated()));
        assertThat(available()).isEqualTo(4);

        clock.advance(Duration.ofDays(8));
        // Il lavoro passa su tutte le aziende e il database e' condiviso tra le classi di test.
        assertThat(orderAdmin.cancelOverdue()).isPositive();

        call(get(ADMIN + "/orders/" + order.get("id").asString()), "")
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(events.stream(OrderCancelled.class).filter(e -> e.tenantId().equals(shop)))
                .singleElement()
                .satisfies(e -> assertThat(e.automatic()).isTrue());
        assertThat(available()).isEqualTo(7);
        assertThat(onHand()).isEqualTo(7);
    }

    @Test
    void pickupWithPaymentOnDeliveryTakesFromThePickupWarehouse() throws Exception {
        String cart = cartWith(2);
        shop(post(SHOP + "/carts/" + cart + "/checkout"), "").andExpect(status().isOk());
        shop(post(SHOP + "/carts/" + cart + "/orders"), """
                        {"email":"luca@example.com","firstName":"Luca","lastName":"Bianchi",
                         "deliveryMethod":"PICKUP","pickupPointId":"%s","paymentMethod":"PAYMENT_CASH_ON_DELIVERY",
                         "termsAccepted":true}
                        """.formatted(pickupPoint))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PROCESSING"))
                .andExpect(jsonPath("$.pickupPointName").value("Ritiro Milano"))
                .andExpect(jsonPath("$.pickupPointAddress").value("Via Roma 1, Milano"))
                .andExpect(jsonPath("$.shipping").value(0))
                .andExpect(jsonPath("$.paymentFee").value(2.00))
                .andExpect(jsonPath("$.total").value(42.00));
        // Scaricata subito, e dal magazzino del punto di ritiro anche se ha priorita' piu' bassa.
        as(() -> {
            var row = stock.overview("TSHIRT", 0, 10).items().getFirst();
            assertThat(row.onHand()).isEqualTo(5);
            assertThat(row.warehouses()).anySatisfy(w -> {
                assertThat(w.warehouseId()).isEqualTo(second);
                assertThat(w.onHand()).isEqualTo(3);
            });
            return null;
        });
    }

    @Test
    void splitShipmentsAreChargedWhenTheCompanyChoosesSo() throws Exception {
        as(() -> inventorySettings.update(new InventorySettingsRequest(15, true, 30, 7)));
        String cart = cartWith(4);
        shop(post(SHOP + "/carts/" + cart + "/checkout"), "")
                .andExpect(jsonPath("$.shipments").value(2))
                .andExpect(jsonPath("$.chargeSplitShipments").value(true));
        // 1.200 grammi: l'Express (fino a 1 kg) non vale; lo Standard si paga due volte.
        shop(post(SHOP + "/carts/" + cart + "/checkout/quote"), "{\"deliveryMethod\":\"SHIPPING\",\"country\":\"SM\"}")
                .andExpect(jsonPath("$.shippingOptions", hasSize(1)))
                .andExpect(jsonPath("$.shipping.amount").value(11.80))
                .andExpect(jsonPath("$.extraShipmentsCharge.amount").value(5.90))
                .andExpect(jsonPath("$.total.amount").value(91.80));
    }

    @Test
    void theCheckoutExpiresAndFollowsCartChanges() throws Exception {
        String cart = cartWith(1);
        Instant start = clock.instant();
        shop(post(SHOP + "/carts/" + cart + "/orders"), shippingOrder("PAYMENT_BANK_TRANSFER"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SHOP_CHECKOUT_NOT_STARTED"));

        shop(post(SHOP + "/carts/" + cart + "/checkout"), "").andExpect(status().isOk());
        assertThat(available()).isEqualTo(6);
        // Cambiare il carrello libera la merce: il checkout va riaperto.
        shop(put(SHOP + "/carts/" + cart + "/lines/" + tshirt), "{\"quantity\":2}")
                .andExpect(status().isOk());
        assertThat(available()).isEqualTo(7);
        shop(post(SHOP + "/carts/" + cart + "/checkout"), "").andExpect(status().isOk());

        clock.advance(Duration.ofMinutes(16));
        shop(post(SHOP + "/carts/" + cart + "/orders"), shippingOrder("PAYMENT_BANK_TRANSFER"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("SHOP_CHECKOUT_EXPIRED"));
        // Riaperto, il timer riparte da capo.
        shop(post(SHOP + "/carts/" + cart + "/checkout"), "")
                .andExpect(jsonPath("$.expiresAt")
                        .value(start.plus(Duration.ofMinutes(31)).toString()));
    }

    @Test
    void invalidChoicesAreRejected() throws Exception {
        String cart = cartWith(1);
        shop(post(SHOP + "/carts/" + cart + "/checkout"), "").andExpect(status().isOk());
        shop(
                        post(SHOP + "/carts/" + cart + "/orders"),
                        shippingOrder("PAYMENT_BANK_TRANSFER").replace("\"IT\"", "\"FR\""))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_SHIPPING_NOT_AVAILABLE"));
        shop(post(SHOP + "/carts/" + cart + "/orders"), shippingOrder("PAYMENT_STRIPE"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_PAYMENT_NOT_AVAILABLE"));
        shop(
                        post(SHOP + "/carts/" + cart + "/orders"),
                        shippingOrder("PAYMENT_BANK_TRANSFER")
                                .replace(
                                        "\"termsAccepted\":true",
                                        "\"termsAccepted\":true,\"invoice\":{\"name\":\"Ditta\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_INVALID_INVOICE_DATA"));
        shop(
                        post(SHOP + "/carts/" + cart + "/orders"),
                        shippingOrder("PAYMENT_BANK_TRANSFER")
                                .replace("\"termsAccepted\":true", "\"termsAccepted\":false"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(ADMIN + "/orders").with(TestTokens.staffOf(shop, "PRODUCTS_MANAGE")))
                .andExpect(status().isForbidden());
    }

    // --- supporto ------------------------------------------------------------------------------

    private String shippingOrder(String paymentMethod) {
        return """
                {"email":"mario@example.com","firstName":"Mario","lastName":"Verdi","deliveryMethod":"SHIPPING",
                 "shippingAddress":{"line":"Via Po 1","postalCode":"10100","city":"Torino","country":"IT"},
                 "shippingRateId":"%s","paymentMethod":"%s","termsAccepted":true}
                """.formatted(standardRate, paymentMethod);
    }

    private String cartWith(int quantity) throws Exception {
        String token = json.readTree(shop(post(SHOP + "/carts"), "{}")
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .get("token")
                .asString();
        shop(put(SHOP + "/carts/" + token + "/lines/" + tshirt), "{\"quantity\":" + quantity + "}")
                .andExpect(status().isOk());
        return token;
    }

    private Integer available() {
        return as(() -> stock.availability(List.of(tshirt)).getFirst().available());
    }

    private int onHand() {
        return as(() -> stock.overview("TSHIRT", 0, 10).items().getFirst().onHand());
    }

    private void receive(UUID warehouse, int quantity) {
        stock.record(new MovementRequest(
                MovementType.RECEIPT, warehouse, tshirt, quantity, new BigDecimal("8"), null, null, null, null));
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

    private JsonNode placed(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private UUID id(ResultActions result) throws Exception {
        return UUID.fromString(placed(result).get("id").asString());
    }

    @Test
    void customersOrderingTogetherAllGetTheirOwnNumber() throws Exception {
        List<String> carts = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            String cart = cartWith(1);
            shop(post(SHOP + "/carts/" + cart + "/checkout"), "").andExpect(status().isOk());
            carts.add(cart);
        }
        List<Future<JsonNode>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(carts.size())) {
            for (String cart : carts) {
                results.add(pool.submit(() -> placed(
                        shop(post(SHOP + "/carts/" + cart + "/orders"), shippingOrder("PAYMENT_BANK_TRANSFER")))));
            }
        }
        Set<String> numbers = new TreeSet<>();
        for (Future<JsonNode> result : results) {
            numbers.add(result.get().path("number").asString());
        }
        assertThat(numbers).containsExactly("W-00001", "W-00002", "W-00003", "W-00004");
    }

    @Test
    void wrongPostalCodesAndProvincesAreRefused() throws Exception {
        String cart = cartWith(1);
        shop(post(SHOP + "/carts/" + cart + "/checkout"), "").andExpect(status().isOk());
        for (String wrong : List.of("\"postalCode\":\"ABC\"", "\"postalCode\":\"10100\",\"province\":\"ZZZZ\"")) {
            shop(
                            post(SHOP + "/carts/" + cart + "/orders"),
                            shippingOrder("PAYMENT_BANK_TRANSFER").replace("\"postalCode\":\"10100\"", wrong))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("SHOP_INVALID_ADDRESS"));
        }
    }
}
