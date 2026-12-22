package it.orbita.marketplace;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.dto.MarketplaceOrder;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.marketplace.channel.ChannelItem;
import it.orbita.marketplace.channel.ListingChannel;
import it.orbita.marketplace.channel.ListingRef;
import it.orbita.marketplace.exception.ChannelException;
import it.orbita.marketplace.service.MarketplaceSyncService;
import it.orbita.support.MovableClock;
import it.orbita.support.ShopScenario;
import it.orbita.support.TestTokens;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cataloghi per Google e Meta e annunci su un marketplace finto, con giacenze e vendite. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({MovableClock.Config.class, MarketplaceIntegrationTest.FakeConfig.class})
class MarketplaceIntegrationTest {

    private static final String CHANNELS = "/api/v1/marketplace/channels";
    private static final String ORDERS = "/api/v1/shop-admin/orders";
    private static final String FAKE = CHANNELS + "/" + FakeChannel.CODE;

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
    MarketplaceSyncService sync;

    @Autowired
    FakeChannel channel;

    @Autowired
    MovableClock clock;

    private ShopScenario shop;

    @BeforeEach
    void openShop() throws Exception {
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 10, List.of());
        channel.reset();
    }

    @Test
    void googleAndMetaReadTheCatalogueAtASecretAddress() throws Exception {
        for (String code : List.of("MARKETPLACE_GOOGLE", "MARKETPLACE_META")) {
            setup(code, true, 2);
            enable(code, true);
            String url = path(code);
            String xml = read(url);
            assertThat(xml)
                    .contains("<g:title>Maglietta</g:title>")
                    .contains("<g:price>20.00 EUR</g:price>")
                    .contains("https://" + shop.domain + "/shop/p/TSHIRT/")
                    .contains(code.endsWith("META") ? "<g:availability>in stock<" : "<g:availability>in_stock<");
            if (code.endsWith("META")) {
                assertThat(xml).contains("<g:quantity_to_sell_on_facebook>8<");
            }
            assertThat(channel(code).get("feedReadAt").isNull()).isFalse();

            shop.staff(post(CHANNELS + "/" + code + "/feed-url"), "").andExpect(status().isOk());
            mvc.perform(get(url)).andExpect(status().isNotFound());
            enable(code, false);
            mvc.perform(get(path(code))).andExpect(status().isNotFound());
        }
        mvc.perform(get("/api/public/feeds/inventato.xml")).andExpect(status().isNotFound());
    }

    @Test
    void publishesUpdatesAndRemovesListings() throws Exception {
        enable(FakeChannel.CODE, true);
        setup(FakeChannel.CODE, false, 3);
        sync.syncDue();
        assertThat(channel.online).containsOnlyKeys("TSHIRT").containsEntry("TSHIRT", 7);
        shop.staff(get(FAKE + "/listings"), "")
                .andExpect(jsonPath("$.items[0].status").value("PUBLISHED"))
                .andExpect(jsonPath("$.items[0].quantity").value(7));

        // Un ordine nel negozio abbassa la quantita' sul marketplace, senza rimandare la scheda.
        shop.paidOrder("anna@example.com", 4, "");
        sync.syncDue();
        assertThat(channel.online).containsEntry("TSHIRT", 7);
        nextRound();
        assertThat(channel.online).containsEntry("TSHIRT", 3);
        assertThat(channel.published).isEqualTo(1);

        // Senza cambiamenti non parte nessuna chiamata.
        nextRound();
        assertThat(channel.updated).isEqualTo(1);

        setup(FakeChannel.CODE, false, 0, "[]");
        sync.syncDue();
        assertThat(channel.online).isEmpty();
        shop.staff(get(FAKE + "/listings"), "").andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void ordersOnTheMarketplaceTakeTheGoodsAndCancellationsGiveThemBack() throws Exception {
        enable(FakeChannel.CODE, true);
        setup(FakeChannel.CODE, true, 0);
        sync.syncDue();
        Instant now = clock.instant();
        channel.orders.add(sale("OLD", "TSHIRT", 5, now.minus(Duration.ofDays(1)), false));
        channel.orders.add(sale("A", "TSHIRT", 2, now, false));
        channel.orders.add(sale("B", "TSHIRT", 50, now, false));
        channel.orders.add(sale("C", "SCONOSCIUTO", 1, now, false));
        nextRound();
        nextRound();
        assertThat(available()).isEqualTo(8);
        assertThat(channel.online).containsEntry("TSHIRT", 8);
        shop.staff(get(ORDERS + "?channel=MARKETPLACE"), "")
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.items[*].marketplace.name", everyItem(is("Finto"))));
        assertThat(channel(FakeChannel.CODE).get("ordersToComplete").asInt()).isEqualTo(2);

        channel.orders.clear();
        channel.orders.add(sale("A", "TSHIRT", 2, now, true));
        nextRound();
        nextRound();
        assertThat(available()).isEqualTo(10);
    }

    @Test
    void anOrderThatCannotBeSavedIsReadAgainWithoutStoppingTheOthers() throws Exception {
        enable(FakeChannel.CODE, true);
        setup(FakeChannel.CODE, true, 0);
        sync.syncDue();
        Instant now = clock.instant();
        channel.currency = "XXX";
        channel.orders.add(sale("A", "TSHIRT", 1, now, false));
        channel.currency = "EUR";
        channel.orders.add(sale("B", "TSHIRT", 1, now, false));
        nextRound();
        assertThat(available()).isEqualTo(9);
        assertThat(channel(FakeChannel.CODE).get("lastError").asString()).startsWith("Ordine A non registrato");

        channel.orders.set(0, sale("A", "TSHIRT", 1, now, false));
        nextRound();
        assertThat(available()).isEqualTo(8);
        assertThat(channel(FakeChannel.CODE).get("lastError").isNull()).isTrue();
    }

    @Test
    void explainsRefusalsAndWaitsWhenTheChannelIsDown() throws Exception {
        enable(FakeChannel.CODE, true);
        setup(FakeChannel.CODE, true, 0);
        channel.failure = ChannelException.refused("Manca la marca");
        sync.syncDue();
        shop.staff(get(FAKE + "/listings?status=ERROR"), "")
                .andExpect(jsonPath("$.items[0].error").value("Manca la marca"));
        int tried = channel.tried;
        nextRound();
        assertThat(channel.tried).as("un rifiuto non si ripete a ogni giro").isEqualTo(tried);

        clock.advance(Duration.ofHours(7));
        channel.failure = ChannelException.unavailable("Credenziali scadute");
        sync.syncDue();
        assertThat(channel(FakeChannel.CODE).get("lastError").asString()).isEqualTo("Credenziali scadute");
        channel.failure = null;
        nextRound();
        assertThat(channel(FakeChannel.CODE).get("lastError").isNull()).isTrue();
        assertThat(channel.online).containsKey("TSHIRT");
    }

    @Test
    void needsThePermission() throws Exception {
        mvc.perform(get(CHANNELS).with(TestTokens.staffOf(shop.tenant, "PRODUCTS_MANAGE")))
                .andExpect(status().isForbidden());
        shop.staff(get(CHANNELS + "/INVENTATO/listings"), "").andExpect(status().isNotFound());
    }

    private void nextRound() {
        clock.advance(Duration.ofMinutes(6));
        sync.syncDue();
    }

    private void enable(String code, boolean enabled) throws Exception {
        shop.staff(put("/api/v1/extensions/" + code), "{\"enabled\":" + enabled + ",\"settings\":{}}")
                .andExpect(status().isOk());
    }

    private void setup(String code, boolean all, int buffer) throws Exception {
        setup(code, all, buffer, "[\"" + shop.product + "\"]");
    }

    private void setup(String code, boolean all, int buffer, String products) throws Exception {
        MockHttpServletRequestBuilder request = put(CHANNELS + "/" + code);
        shop.staff(request, """
                {"storefrontId":"%s","allProducts":%s,"productIds":%s,"stockBuffer":%d,"categories":{}}
                """.formatted(shop.storefront, all, products, buffer))
                .andExpect(status().isOk());
    }

    private JsonNode channel(String code) throws Exception {
        for (JsonNode candidate : shop.read(shop.staff(get(CHANNELS), ""))) {
            if (candidate.get("code").asString().equals(code)) {
                return candidate;
            }
        }
        throw new AssertionError("Canale mancante: " + code);
    }

    private String path(String code) throws Exception {
        return URI.create(channel(code).get("feedUrl").asString()).getPath();
    }

    private String read(String url) throws Exception {
        return mvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    private MarketplaceOrder sale(String id, String sku, int quantity, Instant at, boolean cancelled) {
        return new MarketplaceOrder(
                id,
                at,
                at,
                cancelled,
                true,
                channel.currency,
                new MarketplaceOrder.Buyer("Anna Rossi", null, null, null, null, null),
                null,
                new AddressDto("Via Po 1", "10100", "Torino", "TO", "IT"),
                List.of(new MarketplaceOrder.Line(sku, "Articolo", quantity, new BigDecimal("20"))),
                BigDecimal.ZERO,
                null,
                BigDecimal.ZERO,
                null);
    }

    private Integer available() {
        return shop.inTenant(
                () -> stock.availability(List.of(shop.tshirt)).getFirst().available());
    }

    /** Un marketplace in memoria. */
    static class FakeChannel implements ListingChannel {

        static final String CODE = "MARKETPLACE_FAKE";

        final Map<String, Integer> online = new ConcurrentHashMap<>();
        final List<MarketplaceOrder> orders = new ArrayList<>();
        String currency = "EUR";
        ChannelException failure;
        int published;
        int updated;
        int tried;

        void reset() {
            online.clear();
            orders.clear();
            failure = null;
            published = 0;
            updated = 0;
            tried = 0;
        }

        private void call() {
            tried++;
            if (failure != null) {
                throw failure;
            }
        }

        @Override
        public String code() {
            return CODE;
        }

        @Override
        public String displayName() {
            return "Finto";
        }

        @Override
        public String description() {
            return "Marketplace di prova";
        }

        @Override
        public ListingRef publish(ChannelItem item, ListingRef known, Map<String, String> configuration) {
            call();
            published++;
            online.put(item.sku(), item.quantity());
            return new ListingRef("ann-" + item.sku(), "off-" + item.sku());
        }

        @Override
        public void updateOffer(ChannelItem item, ListingRef known, Map<String, String> configuration) {
            call();
            updated++;
            online.put(item.sku(), item.quantity());
        }

        @Override
        public void withdraw(String sku, ListingRef known, Map<String, String> configuration) {
            online.remove(sku);
        }

        @Override
        public List<MarketplaceOrder> orders(Instant since, Map<String, String> configuration) {
            return List.copyOf(orders);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeConfig {

        @Bean
        FakeChannel fakeChannel() {
            return new FakeChannel();
        }
    }
}
