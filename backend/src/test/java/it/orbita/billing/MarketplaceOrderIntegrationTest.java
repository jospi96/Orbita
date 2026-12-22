package it.orbita.billing;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.dto.MarketplaceOrder;
import it.orbita.ecommerce.dto.MarketplaceOrderImport;
import it.orbita.ecommerce.service.MarketplaceOrderService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.support.MovableClock;
import it.orbita.support.ShopScenario;
import it.orbita.support.TestTokens;
import it.orbita.tenant.service.TenantService;

import static it.orbita.support.ShopScenario.ADMIN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ordini dei marketplace: dall'arrivo, con i dati che mancano, fino alla fattura o al corrispettivo. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(MovableClock.Config.class)
class MarketplaceOrderIntegrationTest {

    private static final String BILLING = "/api/v1/billing";
    private static final String ORDERS = ADMIN + "/orders";
    private static final String EBAY = "MARKETPLACE_EBAY";
    private static final String AMAZON = "MARKETPLACE_AMAZON";
    private static final AddressDto TURIN = new AddressDto("Via Po 1", "10100", "Torino", "TO", "IT");
    private static final MarketplaceOrder.Buyer ANNA =
            new MarketplaceOrder.Buyer("Anna Maria Rossi", "anna@example.com", null, null, null, null);
    private static final MarketplaceOrder.Buyer NOBODY = new MarketplaceOrder.Buyer(null, null, null, null, null, null);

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
    MarketplaceOrderService marketplace;

    @Autowired
    MovableClock clock;

    private ShopScenario shop;

    @BeforeEach
    void openShop() throws Exception {
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 10, List.of());
        shop.staff(put(BILLING + "/settings"), """
                        {"seller":{"name":"Moda S.r.l.","vatId":"IT12345678903","regime":"RF01","line":"Via Roma 1",
                         "postalCode":"20100","city":"Milano","province":"MI"},
                         "receiptsEnabled":true,"autoSend":false,"stampDuty":true,"zeroRateNature":"N2.2"}
                        """).andExpect(status().isOk());
    }

    @Test
    void aCompleteOrderGoesToTheReceiptsAndFollowsTheMarketplace() throws Exception {
        MarketplaceOrder placed = sale("E-1", ANNA, TURIN, "20", "42.00");
        receive(EBAY, "eBay", placed);
        receive(EBAY, "eBay", placed);
        receive(AMAZON, "Amazon", sale("A-1", ANNA, TURIN, "20", null));

        assertThat(available())
                .as("due ordini da due pezzi, il primo letto due volte")
                .isEqualTo(6);
        shop.staff(get(ORDERS + "?channel=MARKETPLACE"), "")
                .andExpect(jsonPath("$.total").value(2));
        shop.staff(get(ORDERS + "?marketplace=" + EBAY + "&q=e-1"), "")
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].status").value("PAID"))
                .andExpect(jsonPath("$.items[0].customerName").value("Anna Maria Rossi"))
                .andExpect(jsonPath("$.items[0].paymentMethod").value("eBay"))
                .andExpect(jsonPath("$.items[0].toComplete").value(false));
        JsonNode order = order("E-1");
        // Due pezzi da 20 e 5,90 di spedizione, pagati 42: il resto e' uno sconto.
        assertThat(order.get("order").get("discountTotal").decimalValue()).isEqualByComparingTo("3.90");
        assertThat(order.get("order").get("total").decimalValue()).isEqualByComparingTo("42.00");
        eventually(() -> billing(order).andExpect(jsonPath("$.receipt").value(true)));
        eventually(() -> receipts().andExpect(jsonPath("$.total").value(87.90)));

        receive(EBAY, "eBay", shipped(placed, "10"));
        receive(EBAY, "eBay", shipped(placed, "10"));
        JsonNode after = order("E-1");
        assertThat(after.get("order").get("status").asString()).isEqualTo("SHIPPED");
        assertThat(after.get("order")
                        .get("parcels")
                        .get(0)
                        .get("trackingNumber")
                        .asString())
                .isEqualTo("T1");
        assertThat(after.get("refunds")).hasSize(1);
        eventually(() -> receipts().andExpect(jsonPath("$.total").value(77.90)));

        shop.staff(get(ORDERS + "/marketplaces"), "")
                .andExpect(jsonPath("$[*].name", containsInAnyOrder("Amazon", "eBay")));
    }

    @Test
    void theOperatorAddsWhatTheMarketplaceDoesNotSay() throws Exception {
        receive(AMAZON, "Amazon", sale("A-2", NOBODY, null, null, null));
        JsonNode order = order("A-2");
        assertThat(order.get("order").get("status").asString()).isEqualTo("PENDING_PAYMENT");
        assertThat(order.get("gaps").get("missing"))
                .extracting(JsonNode::asString)
                .containsExactlyInAnyOrder("CUSTOMER", "ADDRESS", "PRICES");
        assertThat(available()).as("la merce e' venduta comunque").isEqualTo(8);
        shop.staff(get(ORDERS + "?toComplete=true"), "")
                .andExpect(jsonPath("$.total").value(1));
        shop.staff(post(url(order) + "/payment"), "").andExpect(status().isConflict());

        // Prima il cliente, poi i prezzi: si puo' salvare a pezzi.
        shop.staff(put(url(order) + "/marketplace-data"), """
                        {"firstName":"Anna","lastName":"Rossi",
                         "address":{"line":"Via Po 1","postalCode":"10100","city":"Torino","country":"IT"}}
                        """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gaps.missing", hasSize(1)))
                .andExpect(jsonPath("$.gaps.billable").value(false));
        String prices = """
                {"lines":[{"variantId":"%s","title":"Maglietta","unitPrice":15}],"shipping":4,
                 "invoice":{"name":"Anna Rossi","taxCode":"RSSNNA80A41L219X"}}
                """.formatted(shop.tshirt);
        shop.staff(put(url(order) + "/marketplace-data"), prices)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("PAID"))
                .andExpect(jsonPath("$.order.total").value(34.0))
                .andExpect(jsonPath("$.order.vatTotal").value(6.13))
                .andExpect(jsonPath("$.gaps.missing", hasSize(0)));
        assertThat(available()).isEqualTo(8);
        eventually(() -> billing(order).andExpect(jsonPath("$.invoice.total").value(34.0)));

        // Il canale rilegge lo stesso ordine senza dati: quelli dell'operatore restano.
        receive(AMAZON, "Amazon", sale("A-2", NOBODY, null, null, null));
        assertThat(order("A-2").get("order").get("total").decimalValue()).isEqualByComparingTo("34");
        shop.staff(put(url(order) + "/marketplace-data"), prices).andExpect(status().isConflict());
    }

    @Test
    void anUnpaidOrderIsCompletedByTheMarketplaceItself() throws Exception {
        MarketplaceOrder paid = sale("A-3", ANNA, TURIN, "20", null);
        receive(
                AMAZON,
                "Amazon",
                new MarketplaceOrder(
                        "A-3",
                        paid.orderedAt(),
                        null,
                        false,
                        true,
                        null,
                        NOBODY,
                        null,
                        null,
                        List.of(new MarketplaceOrder.Line("SKU", "", 2, null)),
                        BigDecimal.ZERO,
                        null,
                        BigDecimal.ZERO,
                        null));
        assertThat(available()).isEqualTo(8);
        shop.staff(get(ORDERS + "?toComplete=true"), "")
                .andExpect(jsonPath("$.total").value(0));

        receive(AMAZON, "Amazon", paid);
        JsonNode order = order("A-3");
        assertThat(order.get("order").get("status").asString()).isEqualTo("PAID");
        assertThat(order.get("order").get("lastName").asString()).isEqualTo("Rossi");
        assertThat(order.get("order").get("total").decimalValue()).isEqualByComparingTo("45.90");
        assertThat(available()).isEqualTo(8);
    }

    @Test
    void anUnknownArticleIsLinkedToTheProductAndMissingStockIsUnloadedLater() throws Exception {
        MarketplaceOrder unknown = sale("E-4", ANNA, TURIN, "20", null);
        marketplace.receive(shop.tenant, new MarketplaceOrderImport(shop.storefront, EBAY, "eBay", Map.of(), unknown));
        JsonNode order = order("E-4");
        assertThat(order.get("gaps").get("missing").get(0).asString()).isEqualTo("PRODUCT");
        assertThat(available()).isEqualTo(10);
        String unnamed = "{\"lines\":[{\"title\":\"Maglietta\",\"unitPrice\":20}]}";
        shop.staff(put(url(order) + "/marketplace-data"), unnamed)
                .andExpect(jsonPath("$.gaps.missing[0]").value("PRODUCT"));
        shop.staff(put(url(order) + "/marketplace-data"), """
                        {"lines":[{"variantId":"%s","title":"Maglietta","unitPrice":20}]}
                        """.formatted(shop.tshirt))
                .andExpect(jsonPath("$.order.status").value("PAID"));
        assertThat(available()).isEqualTo(8);

        receive(EBAY, "eBay", sale("E-5", 20));
        JsonNode big = order("E-5");
        assertThat(big.get("order").get("status").asString()).isEqualTo("PAID");
        assertThat(big.get("gaps").get("missing").get(0).asString()).isEqualTo("STOCK");
        assertThat(available()).isEqualTo(8);
        shop.staff(post(url(big) + "/marketplace-stock"), "{\"unload\":true}").andExpect(status().isConflict());
        shop.staff(post(url(big) + "/marketplace-stock"), "{\"unload\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gaps.missing", hasSize(0)));
    }

    @Test
    void aVatNumberAsksForAnInvoiceAndACancellationReversesIt() throws Exception {
        MarketplaceOrder.Buyer company =
                new MarketplaceOrder.Buyer("Lia Bianchi", null, null, "Bianchi S.r.l.", null, "IT12345678903");
        MarketplaceOrder placed = sale("E-6", company, TURIN, "20", null);
        receive(EBAY, "eBay", placed);
        JsonNode order = order("E-6");
        eventually(() -> billing(order)
                .andExpect(jsonPath("$.invoice.recipientName").value("Bianchi S.r.l."))
                .andExpect(jsonPath("$.receipt").value(false)));

        clock.advance(Duration.ofMinutes(1));
        receive(EBAY, "eBay", cancelled(placed));
        assertThat(order("E-6").get("order").get("status").asString()).isEqualTo("CANCELLED");
        assertThat(available()).isEqualTo(10);
        eventually(() -> shop.staff(get(BILLING + "/documents?type=CREDIT_NOTE"), "")
                .andExpect(jsonPath("$.total").value(1)));

        // Mai visto e gia' annullato: non diventa un ordine.
        receive(EBAY, "eBay", cancelled(sale("E-7", ANNA, TURIN, "20", null)));
        shop.staff(get(ORDERS + "?marketplace=" + EBAY), "")
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void goodsHeldByTheMarketplaceDoNotLeaveTheWarehouse() throws Exception {
        MarketplaceOrder own = sale("A-8", ANNA, TURIN, "20", null);
        receive(
                AMAZON,
                "Amazon",
                new MarketplaceOrder(
                        own.orderId(),
                        own.orderedAt(),
                        own.paidAt(),
                        false,
                        false,
                        own.currency(),
                        own.buyer(),
                        null,
                        own.address(),
                        own.lines(),
                        own.shipping(),
                        null,
                        own.refunded(),
                        null));
        JsonNode order = order("A-8");
        assertThat(order.get("order").get("status").asString()).isEqualTo("PAID");
        assertThat(available()).isEqualTo(10);
        eventually(() -> billing(order).andExpect(jsonPath("$.receipt").value(true)));
    }

    @Test
    void needsThePermissionAndAMarketplaceOrder() throws Exception {
        String id = shop.order("anna@example.com", 1, "PAYMENT_BANK_TRANSFER")
                .get("id")
                .asString();
        shop.staff(put(ORDERS + "/" + id + "/marketplace-data"), "{}").andExpect(status().isNotFound());
        mvc.perform(get(ORDERS + "/marketplaces").with(TestTokens.staffOf(shop.tenant, "INTEGRATIONS_MANAGE")))
                .andExpect(status().isForbidden());
    }

    // --- supporto ------------------------------------------------------------------------------

    private void receive(String code, String name, MarketplaceOrder order) {
        marketplace.receive(
                shop.tenant,
                new MarketplaceOrderImport(shop.storefront, code, name, Map.of("SKU", shop.tshirt), order));
    }

    /** Due magliette e 5,90 di spedizione; senza prezzo il canale non ha detto gli importi. */
    private MarketplaceOrder sale(
            String id,
            MarketplaceOrder.Buyer buyer,
            @Nullable AddressDto address,
            @Nullable String price,
            @Nullable String total) {
        Instant now = clock.instant();
        return new MarketplaceOrder(
                id,
                now,
                now,
                false,
                true,
                price == null ? null : "EUR",
                buyer,
                null,
                address,
                List.of(new MarketplaceOrder.Line("SKU", "T-shirt", 2, price == null ? null : new BigDecimal(price))),
                price == null ? BigDecimal.ZERO : new BigDecimal("5.90"),
                total == null ? null : new BigDecimal(total),
                BigDecimal.ZERO,
                null);
    }

    private MarketplaceOrder sale(String id, int quantity) {
        MarketplaceOrder order = sale(id, ANNA, TURIN, "20", null);
        return with(
                order,
                List.of(new MarketplaceOrder.Line("SKU", "T-shirt", quantity, new BigDecimal("20"))),
                false,
                "0",
                null);
    }

    private MarketplaceOrder shipped(MarketplaceOrder order, String refunded) {
        return with(order, order.lines(), false, refunded, new MarketplaceOrder.Parcel(clock.instant(), "BRT", "T1"));
    }

    private static MarketplaceOrder cancelled(MarketplaceOrder order) {
        return with(order, order.lines(), true, "0", null);
    }

    private static MarketplaceOrder with(
            MarketplaceOrder order,
            List<MarketplaceOrder.Line> lines,
            boolean cancelled,
            String refunded,
            MarketplaceOrder.@Nullable Parcel parcel) {
        return new MarketplaceOrder(
                order.orderId(),
                order.orderedAt(),
                order.paidAt(),
                cancelled,
                order.ownStock(),
                order.currency(),
                order.buyer(),
                order.note(),
                order.address(),
                lines,
                order.shipping(),
                order.total(),
                new BigDecimal(refunded),
                parcel);
    }

    private JsonNode order(String externalId) throws Exception {
        String id = shop.read(shop.staff(get(ORDERS + "?q=" + externalId), ""))
                .get("items")
                .get(0)
                .get("id")
                .asString();
        return shop.read(shop.staff(get(ORDERS + "/" + id + "/management"), "").andExpect(status().isOk()));
    }

    private static String url(JsonNode management) {
        return ORDERS + "/" + management.get("order").get("id").asString();
    }

    private ResultActions billing(JsonNode management) throws Exception {
        UUID id = UUID.fromString(management.get("order").get("id").asString());
        return shop.staff(get(BILLING + "/orders/" + id), "").andExpect(status().isOk());
    }

    private ResultActions receipts() throws Exception {
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneId.of("Europe/Rome"));
        return shop.staff(get(BILLING + "/receipts?from=" + today.minusDays(30) + "&to=" + today.plusDays(1)), "");
    }

    private Integer available() {
        return shop.inTenant(
                () -> stock.availability(List.of(shop.tshirt)).getFirst().available());
    }

    private interface Check {
        void run() throws Exception;
    }

    private static void eventually(Check check) {
        await().atMost(Duration.ofSeconds(10))
                .pollInterval(Duration.ofMillis(50))
                .untilAsserted(check::run);
    }
}
