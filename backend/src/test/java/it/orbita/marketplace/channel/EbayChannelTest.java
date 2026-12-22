package it.orbita.marketplace.channel;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.json.JsonMapper;

import it.orbita.marketplace.exception.ChannelException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class EbayChannelTest {

    private static final String API = "https://ebay.test";
    private static final Map<String, String> CONFIG = Map.of(
            "clientId", "app",
            "clientSecret", "segreto",
            "refreshToken", "lungo",
            "merchantLocationKey", "MILANO",
            "paymentPolicyId", "1",
            "fulfillmentPolicyId", "2",
            "returnPolicyId", "3",
            "categoryId", "99");

    private MockRestServiceServer server;
    private EbayChannel ebay;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        ebay = new EbayChannel(builder, API, JsonMapper.builder().build(), Clock.systemUTC());
    }

    @Test
    void createsTheItemTheOfferAndPublishesIt() {
        expectToken();
        server.expect(requestTo(API + "/sell/inventory/v1/inventory_item/MAGM"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(header("Authorization", "Bearer breve"))
                .andExpect(header("Content-Language", "it-IT"))
                .andExpect(jsonPath("$.product.title").value("Maglietta & co - M"))
                .andExpect(jsonPath("$.product.ean[0]").value("4006381333931"))
                .andExpect(jsonPath("$.product.aspects.Taglia[0]").value("M"))
                .andExpect(jsonPath("$.availability.shipToLocationAvailability.quantity")
                        .value(4))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));
        server.expect(requestTo(API + "/sell/inventory/v1/offer?sku=MAGM&marketplace_id=EBAY_IT"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).body("{\"errors\":[{\"errorId\":25713}]}"));
        server.expect(requestTo(API + "/sell/inventory/v1/offer"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.categoryId").value("15687"))
                .andExpect(jsonPath("$.pricingSummary.price.value").value("20.00"))
                .andExpect(jsonPath("$.listingPolicies.returnPolicyId").value("3"))
                .andRespond(withSuccess("{\"offerId\":\"77\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(API + "/sell/inventory/v1/offer/77/publish"))
                .andRespond(withSuccess("{\"listingId\":\"1100\"}", MediaType.APPLICATION_JSON));

        assertThat(ebay.publish(ChannelItems.shirt("4006381333931"), ListingRef.NONE, CONFIG))
                .isEqualTo(new ListingRef("1100", "77"));
        server.verify();
    }

    @Test
    void readsTheErrorOfASingleItemInsideASuccessfulAnswer() {
        expectToken();
        server.expect(requestTo(API + "/sell/inventory/v1/bulk_update_price_quantity"))
                .andExpect(jsonPath("$.requests[0].offers[0].offerId").value("77"))
                .andExpect(jsonPath("$.requests[0].offers[0].availableQuantity").value(4))
                .andRespond(withSuccess("""
                        {"responses":[{"statusCode":400,"sku":"MAGM","errors":[{"message":"Prezzo non valido"}]}]}
                        """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> ebay.updateOffer(ChannelItems.shirt(null), new ListingRef("1100", "77"), CONFIG))
                .isInstanceOfSatisfying(ChannelException.class, e -> {
                    assertThat(e.isUnavailable()).isFalse();
                    assertThat(e).hasMessageContaining("Prezzo non valido");
                });
    }

    @Test
    void readsOrdersWithTheirCancellations() {
        expectToken();
        server.expect(request ->
                        assertThat(request.getURI().getQuery()).contains("lastmodifieddate:[2027-02-01T09:00:00Z..]"))
                .andRespond(withSuccess("""
                        {"total":2,"orders":[
                          {"orderId":"01-1","creationDate":"2027-02-01T09:05:00.000Z","cancelStatus":{"cancelState":"NONE_REQUESTED"},
                           "lineItems":[{"lineItemId":"5","sku":"MAGM","quantity":2}]},
                          {"orderId":"01-2","creationDate":"2027-02-01T09:06:00.000Z","cancelStatus":{"cancelState":"CANCELED"},
                           "lineItems":[{"lineItemId":"6","sku":"MAGM","quantity":1}]}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(ebay.sales(Instant.parse("2027-02-01T09:00:00Z"), CONFIG))
                .containsExactly(
                        new ExternalSale("01-1", "5", "MAGM", 2, Instant.parse("2027-02-01T09:05:00Z"), false),
                        new ExternalSale("01-2", "6", "MAGM", 1, Instant.parse("2027-02-01T09:06:00Z"), true));
    }

    @Test
    void wrongCredentialsStopTheWholeRound() {
        server.expect(requestTo(API + "/identity/v1/oauth2/token"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("{\"error\":\"invalid_grant\"}"));

        assertThatThrownBy(() -> ebay.sales(Instant.EPOCH, CONFIG))
                .isInstanceOfSatisfying(
                        ChannelException.class,
                        e -> assertThat(e.isUnavailable()).isTrue());
    }

    private void expectToken() {
        server.expect(requestTo(API + "/identity/v1/oauth2/token"))
                .andRespond(
                        withSuccess("{\"access_token\":\"breve\",\"expires_in\":7200}", MediaType.APPLICATION_JSON));
    }
}
