package it.orbita.ecommerce;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.ecommerce.event.ShopMessageRequested;
import it.orbita.ecommerce.service.OrderAdminService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.support.MovableClock;
import it.orbita.support.ShopScenario;
import it.orbita.tenant.service.TenantService;

import static it.orbita.support.ShopScenario.ADMIN;
import static it.orbita.support.ShopScenario.SHOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Preventivi attraverso le API vere: dal gestionale al link del cliente, fino all'ordine e al riordino. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
@Import(MovableClock.Config.class)
class QuoteIntegrationTest {

    private static final String QUOTES = ADMIN + "/quotes";
    private static final String REORDER = "/api/v1/inventory/reorder";
    private static final String FREE_LINE = """
            {"code":"SU-MISURA","title":"Tavolo su misura","quantity":2,"listPrice":100,"discountPercent":0,
             "shipping":15,"vatRate":10,"physical":true,"toOrder":%s,"unitCost":60}""";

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
    OrderAdminService orders;

    @Autowired
    ApplicationEvents events;

    private ShopScenario shop;

    @BeforeEach
    void createShop() throws Exception {
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 10, List.of());
    }

    @Test
    void theCustomerBuysTheQuoteFromTheLinkAtTheAgreedPrices() throws Exception {
        JsonNode quote = create("PAY_NOW", tshirtLine(3) + "," + FREE_LINE.formatted("true"));
        assertThat(quote.get("number").asString()).isEqualTo("P-00001");
        assertThat(quote.get("status").asString()).isEqualTo("DRAFT");
        // 3 magliette a 20 euro meno il 10% + 2 tavoli da 100, spedizioni 4 + 15.
        assertThat(quote.get("total").decimalValue()).isEqualByComparingTo("273.00");
        String link = SHOP + "/quotes/" + quote.get("token").asString();
        shop.customer(get(link), "").andExpect(status().isNotFound());

        send(quote).andExpect(jsonPath("$.status").value("SENT"));
        assertThat(events.stream(ShopMessageRequested.class)).singleElement().satisfies(message -> {
            assertThat(message.subject()).isEqualTo("Il tuo preventivo P-00001");
            assertThat(message.email()).isEqualTo("anna@example.com");
            assertThat(message.body())
                    .contains(
                            "Come d'accordo",
                            "273,00 EUR",
                            "Il preventivo vale fino al",
                            "https://" + shop.domain + "/shop/quote/"
                                    + quote.get("token").asString());
        });

        shop.customer(get(link), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].unitPrice").value(18.00))
                .andExpect(jsonPath("$.lines[1].title").value("Tavolo su misura"))
                .andExpect(jsonPath("$.lines[1].unitCost").doesNotExist())
                .andExpect(jsonPath("$.needsDelivery").value(true))
                .andExpect(jsonPath("$.allCountries").value(true))
                .andExpect(jsonPath("$.paymentMethods", hasSize(2)));
        shop.customer(post(link + "/summary"), """
                        {"deliveryMethod":"PICKUP","pickupPointId":"%s"}
                        """.formatted(shop.pickupPoint))
                .andExpect(jsonPath("$.total.amount").value(254.00));

        JsonNode order = shop.read(buy(quote, 1, "PAYMENT_BANK_TRANSFER").andExpect(status().isCreated()));
        assertThat(order.get("number").asString()).isEqualTo("W-00001");
        assertThat(order.get("total").decimalValue()).isEqualByComparingTo("273.00");
        assertThat(order.get("shipping").decimalValue()).isEqualByComparingTo("19.00");
        // 54 + 19 di spedizione al 22%, 200 al 10%.
        assertThat(order.get("vatTotal").decimalValue()).isEqualByComparingTo("31.34");
        assertThat(available()).isEqualTo(7);
        buy(quote, 1, "PAYMENT_BANK_TRANSFER").andExpect(status().isConflict());
        shop.customer(get(link), "")
                .andExpect(jsonPath("$.status").value("ORDERED"))
                .andExpect(jsonPath("$.orderToken").value(order.get("token").asString()));

        shop.staff(get(REORDER), "").andExpect(jsonPath("$.specialOrders", hasSize(0)));
        String url = ADMIN + "/orders/" + order.get("id").asString();
        shop.staff(post(url + "/payment"), "").andExpect(status().isOk());
        JsonNode special = shop.read(shop.staff(get(REORDER), "")
                        .andExpect(jsonPath("$.specialOrders", hasSize(1)))
                        .andExpect(jsonPath("$.specialOrders[0].reference").value("W-00001"))
                        .andExpect(jsonPath("$.specialOrders[0].quantity").value(2)))
                .get("specialOrders")
                .get(0);
        assertThat(shop.staff(get(REORDER + "/csv"), "")
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8))
                .contains(";SU-MISURA;Tavolo su misura;2;60,00");
        shop.staff(put(REORDER + "/special-orders/" + special.get("id").asString()), "{\"status\":\"ORDERED\"}")
                .andExpect(jsonPath("$.status").value("ORDERED"));

        shop.staff(get(ADMIN + "/orders"), "")
                .andExpect(jsonPath("$.items[0].channel").value("QUOTE"));
        shop.staff(get(url + "/management"), "")
                .andExpect(jsonPath("$.history[0].description").value("Dal preventivo P-00001"));
        shop.staff(get(ADMIN + "/picking-list"), "")
                .andExpect(jsonPath("$.warehouses[0].lines", hasSize(1)))
                .andExpect(jsonPath("$.offStock[0].title").value("Tavolo su misura"));
    }

    @Test
    void anExpiredQuoteIsExtendedAndSentAgain() throws Exception {
        shop.staff(put(ADMIN + "/storefronts/" + shop.storefront), """
                        {"name":"Abbigliamento","active":true,"basePath":"shop","defaultLanguage":"it",
                         "languages":["it"],"defaultCurrency":"EUR","currencies":["EUR"],"email":"negozio@example.com"}
                        """).andExpect(status().isOk());
        JsonNode quote = create("PAY_NOW", tshirtLine(1));
        send(quote).andExpect(status().isOk());
        String link = SHOP + "/quotes/" + quote.get("token").asString();
        clock.advance(Duration.ofDays(15));

        shop.customer(get(link), "").andExpect(jsonPath("$.expired").value(true));
        buy(quote, 1, "PAYMENT_BANK_TRANSFER")
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("SHOP_QUOTE_EXPIRED"));
        shop.customer(post(link + "/extension"), "{\"note\":\"Mi serve una settimana\"}")
                .andExpect(jsonPath("$.extensionAsked").value(true));
        shop.customer(post(link + "/extension"), "{}").andExpect(status().isOk());
        assertThat(events.stream(ShopMessageRequested.class).skip(1))
                .singleElement()
                .satisfies(message -> {
                    assertThat(message.email()).isEqualTo("negozio@example.com");
                    assertThat(message.body()).contains("Anna Rossi", "P-00001", "Mi serve una settimana");
                });
        shop.staff(get(QUOTES), "")
                .andExpect(jsonPath("$.items[0].extensionAsked").value(true));
        send(quote)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_INVALID_QUOTE"));

        shop.staff(put(url(quote)), body("PAY_NOW", inDays(14), tshirtLine(2)))
                .andExpect(jsonPath("$.status").value("DRAFT"));
        // Finche' non si rimanda, il cliente non vede le modifiche.
        shop.customer(get(link), "")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SHOP_QUOTE_STATE"));
        send(quote).andExpect(jsonPath("$.extensionAskedAt").doesNotExist());
        buy(quote, 1, "PAYMENT_BANK_TRANSFER")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SHOP_QUOTE_CHANGED"));
        buy(quote, 2, "PAYMENT_BANK_TRANSFER").andExpect(status().isCreated());
        shop.staff(put(url(quote)), body("PAY_NOW", inDays(14), tshirtLine(1))).andExpect(status().isConflict());
    }

    @Test
    void anAcceptedQuoteIsPaidLaterEvenAfterItsDate() throws Exception {
        JsonNode quote = create("ACCEPT_FIRST", tshirtLine(1));
        send(quote).andExpect(status().isOk());
        String link = SHOP + "/quotes/" + quote.get("token").asString();
        buy(quote, 1, "PAYMENT_BANK_TRANSFER").andExpect(status().isConflict());
        shop.customer(post(link + "/accept"), "{\"revision\":7}").andExpect(status().isConflict());
        shop.customer(post(link + "/accept"), "{\"revision\":1}")
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        clock.advance(Duration.ofDays(20));
        buy(quote, 1, "PAYMENT_BANK_TRANSFER").andExpect(status().isCreated());
        assertThat(available()).isEqualTo(9);

        // Il bonifico non arriva: l'ordine si annulla da solo e il preventivo torna da pagare.
        clock.advance(Duration.ofDays(30));
        orders.cancelOverdue();
        assertThat(available()).isEqualTo(10);
        shop.customer(get(link), "")
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.expired").value(false))
                .andExpect(jsonPath("$.orderToken").doesNotExist());
        buy(quote, 1, "PAYMENT_CASH_ON_DELIVERY").andExpect(status().isCreated());
    }

    @Test
    void aQuoteOfOnlyFreeLinesNeedsNoStock() throws Exception {
        JsonNode quote = create("PAY_NOW", FREE_LINE.formatted("true") + "," + FREE_LINE.formatted("false"));
        send(quote).andExpect(status().isOk());
        JsonNode order = shop.read(buy(quote, 1, "PAYMENT_CASH_ON_DELIVERY").andExpect(status().isCreated()));
        // In contrassegno l'ordine e' gia' confermato: si ordina subito, ma solo la riga con il flag.
        shop.staff(get(REORDER), "").andExpect(jsonPath("$.specialOrders", hasSize(1)));
        String url = ADMIN + "/orders/" + order.get("id").asString();
        shop.staff(post(url + "/cancel"), "").andExpect(status().isOk());
        shop.staff(get(REORDER), "").andExpect(jsonPath("$.specialOrders", hasSize(0)));

        order = shop.read(buy(quote, 1, "PAYMENT_BANK_TRANSFER").andExpect(status().isCreated()));
        url = ADMIN + "/orders/" + order.get("id").asString();
        shop.staff(post(url + "/payment"), "").andExpect(status().isOk());
        shop.staff(post(url + "/shipments"), "{}").andExpect(status().isOk());
        shop.staff(post(url + "/steps"), "{\"step\":\"DELIVERED\"}").andExpect(status().isOk());
        JsonNode item = shop.read(shop.customer(
                                post(SHOP + "/orders/" + order.get("token").asString() + "/returns"),
                                "{\"reason\":\"Rovinato\",\"lines\":[{\"orderLine\":0,\"quantity\":1}]}")
                        .andExpect(status().isOk()))
                .get("returns")
                .get(0);
        String back = ADMIN + "/returns/" + item.get("id").asString();
        shop.staff(post(back + "/decision"), "{\"approved\":true}").andExpect(status().isOk());
        shop.staff(post(back + "/receipt"), "{}")
                .andExpect(jsonPath("$.status").value("RECEIVED"))
                .andExpect(jsonPath("$.suggestedRefund").value(100.00));
    }

    @Test
    void theOperatorPicksArticlesAndGetsClearErrors() throws Exception {
        shop.staff(get(QUOTES + "/articles").param("q", "maglietta"), "")
                .andExpect(jsonPath("$[0].price").value(20))
                .andExpect(jsonPath("$[0].available").value(10))
                .andExpect(jsonPath("$[0].averageCost").value(8));
        shop.staff(put(QUOTES + "/settings"), "{\"validDays\":10,\"paymentMode\":\"ACCEPT_FIRST\"}")
                .andExpect(status().isOk());
        shop.staff(get(QUOTES + "/settings"), "")
                .andExpect(jsonPath("$.validDays").value(10));

        shop.staff(post(QUOTES), body("PAY_NOW", inDays(14), tshirtLine(1)).replace("\"EUR\"", "\"USD\""))
                .andExpect(jsonPath("$.code").value("SHOP_CURRENCY_NOT_AVAILABLE"));
        shop.staff(
                        post(QUOTES),
                        body(
                                "PAY_NOW",
                                inDays(14),
                                FREE_LINE
                                        .formatted("true")
                                        .replace("100,", "0,")
                                        .replace("15,", "0,")))
                .andExpect(jsonPath("$.code").value("SHOP_INVALID_QUOTE"));
        shop.staff(
                        post(QUOTES),
                        body(
                                "PAY_NOW",
                                inDays(14),
                                tshirtLine(1)
                                        .replace(
                                                shop.tshirt.toString(),
                                                UUID.randomUUID().toString())))
                .andExpect(jsonPath("$.code").value("SHOP_PRODUCT_NOT_AVAILABLE"));

        JsonNode quote = create("PAY_NOW", tshirtLine(1));
        send(quote).andExpect(status().isOk());
        shop.staff(post(url(quote) + "/cancel"), "")
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        shop.customer(get(SHOP + "/quotes/" + quote.get("token").asString()), "")
                .andExpect(status().isConflict());
        shop.staff(get(QUOTES).param("status", "CANCELLED").param("q", "rossi"), "")
                .andExpect(jsonPath("$.total").value(1));
    }

    // --- supporto ------------------------------------------------------------------------------

    private String tshirtLine(int quantity) {
        return """
                {"variantId":"%s","title":"Maglietta","quantity":%d,"listPrice":20,"discountPercent":10,
                 "shipping":4,"vatRate":0,"physical":false,"toOrder":true}""".formatted(shop.tshirt, quantity);
    }

    private String body(String paymentMode, String validUntil, String lines) {
        return """
                {"storefrontId":"%s","language":"it","currency":"EUR","email":"Anna@example.com",
                 "firstName":"Anna","lastName":"Rossi","validUntil":"%s","paymentMode":"%s",
                 "customerMessage":"Come d'accordo","internalNote":"Cliente storico","lines":[%s]}
                """.formatted(shop.storefront, validUntil, paymentMode, lines);
    }

    private JsonNode create(String paymentMode, String lines) throws Exception {
        return shop.read(
                shop.staff(post(QUOTES), body(paymentMode, inDays(14), lines)).andExpect(status().isCreated()));
    }

    private String inDays(int days) {
        return LocalDate.ofInstant(clock.instant(), ZoneId.of("Europe/Rome"))
                .plusDays(days)
                .toString();
    }

    private static String url(JsonNode quote) {
        return QUOTES + "/" + quote.get("id").asString();
    }

    private ResultActions send(JsonNode quote) throws Exception {
        return shop.staff(post(url(quote) + "/send"), "");
    }

    private ResultActions buy(JsonNode quote, int revision, String paymentMethod) throws Exception {
        return shop.customer(post(SHOP + "/quotes/" + quote.get("token").asString() + "/orders"), """
                {"revision":%d,"order":{"email":"anna@example.com","firstName":"Anna","lastName":"Rossi",
                 "deliveryMethod":"SHIPPING","termsAccepted":true,"paymentMethod":"%s",
                 "shippingAddress":{"line":"Via Po 1","postalCode":"10100","city":"Torino","province":"TO","country":"IT"}}}
                """.formatted(
                        revision, paymentMethod));
    }

    private int available() {
        return shop.inTenant(
                () -> stock.availability(List.of(shop.tshirt)).getFirst().available());
    }
}
