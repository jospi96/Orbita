package it.orbita.marketplace.channel;

import java.math.BigDecimal;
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

import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.dto.MarketplaceOrder;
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
    void readsOrdersWithBuyerPricesAndRefunds() {
        expectToken();
        server.expect(request ->
                        assertThat(request.getURI().getQuery()).contains("lastmodifieddate:[2027-02-01T09:00:00Z..]"))
                .andRespond(withSuccess("""
                        {"total":2,"orders":[
                          {"orderId":"01-1","creationDate":"2027-02-01T09:05:00.000Z",
                           "lastModifiedDate":"2027-02-02T10:00:00.000Z",
                           "orderPaymentStatus":"PARTIALLY_REFUNDED","orderFulfillmentStatus":"FULFILLED",
                           "cancelStatus":{"cancelState":"NONE_REQUESTED"},"buyerCheckoutNotes":"Citofono 3",
                           "buyer":{"username":"mrossi","taxIdentifier":{"taxpayerId":"RSSMRA80A01H501U",
                                      "taxIdentifierType":"CODICE_FISCALE","issuingCountry":"IT"},
                                    "buyerRegistrationAddress":{"fullName":"Mario Rossi","email":"m@example.com"}},
                           "fulfillmentStartInstructions":[{"shippingStep":{"shipTo":{"fullName":"Lia Bianchi",
                             "primaryPhone":{"phoneNumber":"333"},
                             "contactAddress":{"addressLine1":"Via Po 1","addressLine2":"Scala B","city":"Torino",
                               "stateOrProvince":"TO","postalCode":"10100","countryCode":"IT"}}}}],
                           "pricingSummary":{"priceSubtotal":{"value":"40.01","currency":"EUR"},
                             "deliveryCost":{"value":"5.90","currency":"EUR"},
                             "deliveryDiscount":{"value":"-1.90","currency":"EUR"},
                             "priceDiscount":{"value":"-4.00","currency":"EUR"},
                             "total":{"value":"40.01","currency":"EUR"}},
                           "paymentSummary":{"payments":[{"paymentDate":"2027-02-01T09:07:00.000Z"}],
                             "refunds":[{"amount":{"value":"3.00","currency":"EUR"},"refundStatus":"REFUNDED"},
                                        {"amount":{"value":"9.00","currency":"EUR"},"refundStatus":"PENDING"}]},
                           "lineItems":[{"lineItemId":"5","sku":"MAGM","title":"Maglietta","quantity":2,
                                         "lineItemCost":{"value":"40.01","currency":"EUR"}}]},
                          {"orderId":"01-2","creationDate":"2027-02-01T09:06:00.000Z","orderPaymentStatus":"PENDING",
                           "cancelStatus":{"cancelState":"CANCELED"},
                           "lineItems":[{"lineItemId":"6","sku":"MAGM","quantity":1}]}]}
                        """, MediaType.APPLICATION_JSON));

        List<MarketplaceOrder> orders = ebay.orders(Instant.parse("2027-02-01T09:00:00Z"), CONFIG);

        assertThat(orders.getFirst())
                .isEqualTo(new MarketplaceOrder(
                        "01-1",
                        Instant.parse("2027-02-01T09:05:00Z"),
                        Instant.parse("2027-02-01T09:07:00Z"),
                        false,
                        true,
                        "EUR",
                        new MarketplaceOrder.Buyer(
                                "Lia Bianchi", "m@example.com", "333", null, "RSSMRA80A01H501U", null),
                        "Citofono 3\nAcquistato da Mario Rossi",
                        new AddressDto("Via Po 1, Scala B", "10100", "Torino", "TO", "IT"),
                        // 40,01 non si divide per due: il centesimo in piu' torna indietro con il totale
                        List.of(new MarketplaceOrder.Line("MAGM", "Maglietta", 2, new BigDecimal("20.01"))),
                        new BigDecimal("4.00"),
                        new BigDecimal("40.01"),
                        new BigDecimal("3.00"),
                        new MarketplaceOrder.Parcel(Instant.parse("2027-02-02T10:00:00Z"), null, null)));
        MarketplaceOrder cancelled = orders.getLast();
        assertThat(cancelled.cancelled()).isTrue();
        assertThat(cancelled.paidAt()).isNull();
        assertThat(cancelled.address()).isNull();
        assertThat(cancelled.lines().getFirst().unitPrice()).isNull();
    }

    @Test
    void wrongCredentialsStopTheWholeRound() {
        server.expect(requestTo(API + "/identity/v1/oauth2/token"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("{\"error\":\"invalid_grant\"}"));

        assertThatThrownBy(() -> ebay.orders(Instant.EPOCH, CONFIG))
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
