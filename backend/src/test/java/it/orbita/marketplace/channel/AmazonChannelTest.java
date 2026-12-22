package it.orbita.marketplace.channel;

import java.time.Clock;
import java.time.Instant;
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

class AmazonChannelTest {

    private static final String API = "https://amazon.test";
    private static final String LOGIN = "https://login.test/token";
    private static final String LISTING = API + "/listings/2021-08-01/items/A1/MAGM?marketplaceIds=APJ6JRA9NG5V4";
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
    void readsAllPagesAndSkipsOrdersShippedByAmazon() {
        expectToken();
        String orders = API + "/orders/2026-01-01/orders?lastUpdatedAfter=2027-02-01T09%3A00%3A00Z"
                + "&marketplaceIds=APJ6JRA9NG5V4&maxResultsPerPage=100&includedData=FULFILLMENT";
        answer(orders, """
                {"pagination":{"nextToken":"due"},"orders":[
                  {"orderId":"4-1","createdTime":"2027-02-01T09:05:00Z",
                   "fulfillment":{"fulfillmentStatus":"UNSHIPPED","fulfilledBy":"MERCHANT"},
                   "orderItems":[{"orderItemId":"9","quantityOrdered":2,"product":{"sellerSku":"MAGM"}}]},
                  {"orderId":"4-2","createdTime":"2027-02-01T09:05:00Z",
                   "fulfillment":{"fulfillmentStatus":"SHIPPED","fulfilledBy":"AMAZON"},
                   "orderItems":[{"orderItemId":"8","quantityOrdered":1,"product":{"sellerSku":"MAGM"}}]}]}
                """);
        answer(orders + "&paginationToken=due", """
                {"orders":[{"orderId":"4-3","createdTime":"2027-02-01T09:06:00Z",
                   "fulfillment":{"fulfillmentStatus":"CANCELLED","fulfilledBy":"MERCHANT"},
                   "orderItems":[{"orderItemId":"7","quantityOrdered":1,"product":{"sellerSku":"MAGM"}}]}]}
                """);

        assertThat(amazon.sales(Instant.parse("2027-02-01T09:00:00Z"), CONFIG))
                .containsExactly(
                        new ExternalSale("4-1", "9", "MAGM", 2, Instant.parse("2027-02-01T09:05:00Z"), false),
                        new ExternalSale("4-3", "7", "MAGM", 1, Instant.parse("2027-02-01T09:06:00Z"), true));
        server.verify();
    }

    private void expectToken() {
        answer(LOGIN, "{\"access_token\":\"breve\",\"expires_in\":3600}");
    }

    private void answer(String url, String body) {
        server.expect(requestTo(url)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }
}
