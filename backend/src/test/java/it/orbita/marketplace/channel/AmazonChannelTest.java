package it.orbita.marketplace.channel;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.json.JsonMapper;

import it.orbita.ecommerce.dto.MarketplaceOrder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AmazonChannelTest {

    private static final String API = "https://amazon.test";
    private static final String LOGIN = "https://login.test/token";
    private static final String LISTING = API + "/listings/2021-08-01/items/A1/MAGM?marketplaceIds=APJ6JRA9NG5V4";
    private static final String ORDERS = API + "/orders/2026-01-01/orders?lastUpdatedAfter=2027-02-01T09%3A00%3A00Z"
            + "&marketplaceIds=APJ6JRA9NG5V4&maxResultsPerPage=100&includedData=FULFILLMENT%2CPROCEEDS%2CTAX%2CPACKAGES";
    private static final Map<String, String> CONFIG =
            Map.of("sellerId", "A1", "clientId", "app", "clientSecret", "segreto", "refreshToken", "lungo");

    private MockRestServiceServer server;
    private AmazonChannel amazon;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        amazon = new AmazonChannel(builder, API, LOGIN, JsonMapper.builder().build(), Clock.systemUTC());
    }

    @Test
    void addsAnOfferToTheProductFoundByBarcode() {
        expectToken();
        answer(
                API + "/catalog/2022-04-01/items?identifiers=4006381333931&identifiersType=EAN"
                        + "&marketplaceIds=APJ6JRA9NG5V4",
                "{\"items\":[{\"asin\":\"B00X\"}]}");
        server.expect(requestTo(LISTING))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(header("x-amz-access-token", "breve"))
                .andExpect(jsonPath("$.requirements").value("LISTING_OFFER_ONLY"))
                .andExpect(jsonPath("$.attributes.merchant_suggested_asin[0].value")
                        .value("B00X"))
                .andExpect(jsonPath("$.attributes.purchasable_offer[0].our_price[0].schedule[0].value_with_tax")
                        .value(20.0))
                .andExpect(jsonPath("$.attributes.fulfillment_availability[0].quantity")
                        .value(4))
                .andRespond(withSuccess("{\"sku\":\"MAGM\",\"status\":\"ACCEPTED\"}", MediaType.APPLICATION_JSON));

        assertThat(amazon.publish(ChannelItems.shirt("4006381333931"), ListingRef.NONE, CONFIG))
                .isEqualTo(new ListingRef("B00X", null));
        server.verify();
    }

    @Test
    void explainsWhyAnOfferIsRefused() {
        assertThatThrownBy(() -> amazon.publish(ChannelItems.shirt("123"), ListingRef.NONE, CONFIG))
                .hasMessageContaining("codice a barre");

        expectToken();
        server.expect(requestTo(LISTING))
                .andExpect(method(HttpMethod.PATCH))
                .andRespond(withSuccess("""
                        {"status":"INVALID","issues":[{"severity":"WARNING","message":"avviso"},
                                                      {"severity":"ERROR","message":"Prezzo troppo alto"}]}
                        """, MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> amazon.updateOffer(ChannelItems.shirt(null), new ListingRef("B00X", null), CONFIG))
                .hasMessage("Amazon: Prezzo troppo alto");
    }

    @Test
    void readsAllPagesOfOrders() {
        expectToken();
        answer(ORDERS + "%2CBUYER%2CRECIPIENT", """
                {"pagination":{"nextToken":"due"},"orders":[
                  {"orderId":"4-1","createdTime":"2027-02-01T09:05:00Z","lastUpdatedTime":"2027-02-02T09:05:00Z",
                   "buyer":{"buyerName":"Mario Rossi","buyerEmail":"x@marketplace.example"},
                   "recipient":{"deliveryAddress":{"name":"Mario Rossi","addressLine1":"Via Po 1","city":"Torino",
                      "stateOrRegion":"TO","postalCode":"10100","countryCode":"IT","phone":"333"}},
                   "tax":{"taxRegistrations":[{"entityType":"BUYER","legalName":"Rossi S.r.l.",
                      "taxRegistrationType":"VAT","taxRegistrationNumber":"IT12345678903"},
                      {"entityType":"MERCHANT","taxRegistrationNumber":"IT00000000000"}]},
                   "fulfillment":{"fulfillmentStatus":"SHIPPED","fulfilledBy":"MERCHANT"},
                   "packages":[{"carrier":"BRT","trackingNumber":"T1","shipTime":"2027-02-02T08:00:00Z"}],
                   "orderItems":[{"orderItemId":"9","quantityOrdered":2,
                     "product":{"sellerSku":"MAGM","title":"Maglietta"},
                     "proceeds":{"proceedsTotal":{"amount":"45.90","currencyCode":"EUR"},"breakdowns":[
                       {"type":"ITEM","subtotal":{"amount":"32.79"}},
                       {"type":"SHIPPING","subtotal":{"amount":"4.84"}},
                       {"type":"TAX","subtotal":{"amount":"8.27"},"detailedBreakdowns":[
                          {"subtype":"ITEM","value":{"amount":"7.21"}},
                          {"subtype":"SHIPPING","value":{"amount":"1.06"}}]}]}}]},
                  {"orderId":"4-2","createdTime":"2027-02-01T09:05:00Z",
                   "fulfillment":{"fulfillmentStatus":"UNSHIPPED","fulfilledBy":"AMAZON"},
                   "orderItems":[{"orderItemId":"8","quantityOrdered":1,"product":{"sellerSku":"MAGM"},
                     "proceeds":{"proceedsTotal":{"amount":"22.00","currencyCode":"EUR"},"breakdowns":[
                       {"type":"ITEM","subtotal":{"amount":"20.00"}},
                       {"type":"SHIPPING","subtotal":{"amount":"5.00"}},
                       {"type":"DISCOUNT","subtotal":{"amount":"3.00"},"detailedBreakdowns":[
                          {"subtype":"SHIPPING","value":{"amount":"3.00"}}]},
                       {"type":"TAX","subtotal":{"amount":"3.97"}}]}}]}]}
                """);
        answer(ORDERS + "%2CBUYER%2CRECIPIENT&paginationToken=due", """
                {"orders":[{"orderId":"4-3","createdTime":"2027-02-01T09:06:00Z",
                   "fulfillment":{"fulfillmentStatus":"PENDING","fulfilledBy":"MERCHANT"},
                   "orderItems":[{"orderItemId":"7","quantityOrdered":1,"product":{"sellerSku":"MAGM"}}]}]}
                """);

        List<MarketplaceOrder> orders = amazon.orders(Instant.parse("2027-02-01T09:00:00Z"), CONFIG);

        assertThat(orders)
                .extracting(MarketplaceOrder::orderId, MarketplaceOrder::ownStock)
                .containsExactly(tuple("4-1", true), tuple("4-2", false), tuple("4-3", true));
        MarketplaceOrder first = orders.getFirst();
        assertThat(first.buyer())
                .isEqualTo(new MarketplaceOrder.Buyer(
                        "Mario Rossi", "x@marketplace.example", "333", "Rossi S.r.l.", null, "12345678903"));
        // Qui l'IVA e' a parte: si aggiunge ai prezzi.
        assertThat(first.lines().getFirst().unitPrice()).isEqualByComparingTo("20.00");
        assertThat(first.shipping()).isEqualByComparingTo("5.90");
        assertThat(first.total()).isEqualByComparingTo("45.90");
        assertThat(first.parcel())
                .isEqualTo(new MarketplaceOrder.Parcel(Instant.parse("2027-02-02T08:00:00Z"), "BRT", "T1"));
        // Qui i prezzi la comprendono gia'.
        MarketplaceOrder second = orders.get(1);
        assertThat(second.lines().getFirst().unitPrice()).isEqualByComparingTo("20.00");
        assertThat(second.shipping()).isEqualByComparingTo("2.00");
        assertThat(second.paidAt()).isEqualTo(second.orderedAt());
        MarketplaceOrder waiting = orders.getLast();
        assertThat(waiting.paidAt()).isNull();
        assertThat(waiting.total()).isNull();
        server.verify();
    }

    @Test
    void readsOrdersEvenWithoutTheRoleForCustomerData() {
        expectToken();
        server.expect(requestTo(ORDERS + "%2CBUYER%2CRECIPIENT")).andRespond(withStatus(HttpStatus.FORBIDDEN));
        answer(ORDERS, """
                {"orders":[{"orderId":"4-1","createdTime":"2027-02-01T09:06:00Z",
                   "fulfillment":{"fulfillmentStatus":"UNSHIPPED","fulfilledBy":"MERCHANT"},
                   "orderItems":[{"orderItemId":"7","quantityOrdered":1,"product":{"sellerSku":"MAGM"},
                     "proceeds":{"proceedsTotal":{"amount":"20.00","currencyCode":"EUR"}}}]}]}
                """);

        MarketplaceOrder order =
                amazon.orders(Instant.parse("2027-02-01T09:00:00Z"), CONFIG).getFirst();

        assertThat(order.buyer().name()).isNull();
        assertThat(order.address()).isNull();
        assertThat(order.lines().getFirst().unitPrice()).isEqualByComparingTo("20.00");
        server.verify();
    }

    private void expectToken() {
        answer(LOGIN, "{\"access_token\":\"breve\",\"expires_in\":3600}");
    }

    private void answer(String url, String body) {
        server.expect(requestTo(url)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }
}
