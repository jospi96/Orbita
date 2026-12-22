package it.orbita.marketplace.channel;

import java.math.RoundingMode;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.extension.spi.ExtensionSetting;
import it.orbita.marketplace.exception.ChannelException;
import it.orbita.shared.util.Strings;

/**
 * Offerte su Amazon con la Selling Partner API. Orbita non crea schede nuove: trova quella esistente
 * dal codice a barre e ci aggiunge l'offerta dell'azienda, spedita da lei.
 */
@Component
class AmazonChannel implements ListingChannel {

    static final String CODE = "MARKETPLACE_AMAZON";
    static final String ITALY = "APJ6JRA9NG5V4";
    private static final String LISTINGS = "/listings/2021-08-01/items/{seller}/{sku}?marketplaceIds={marketplace}";
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
    private static final int MAX_PAGES = 50;

    private final ChannelHttp http;
    private final String baseUrl;
    private final String loginUrl;
    private final Clock clock;

    @Autowired
    AmazonChannel(
            @Value("${orbita.marketplace.amazon.base-url:https://sellingpartnerapi-eu.amazon.com}") String baseUrl,
            @Value("${orbita.marketplace.amazon.login-url:https://api.amazon.com/auth/o2/token}") String loginUrl,
            JsonMapper json,
            Clock clock) {
        this(ChannelHttp.builder(), baseUrl, loginUrl, json, clock);
    }

    AmazonChannel(RestClient.Builder http, String baseUrl, String loginUrl, JsonMapper json, Clock clock) {
        this.http = new ChannelHttp("Amazon", http, json, clock);
        this.baseUrl = baseUrl;
        this.loginUrl = loginUrl;
        this.clock = clock;
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public String displayName() {
        return "Amazon";
    }

    @Override
    public String description() {
        return "Aggiunge le tue offerte ai prodotti gia' presenti su Amazon, riconosciuti dal codice a barre,"
                + " tiene allineati prezzi e giacenze e scarica le vendite spedite da te.";
    }

    @Override
    public List<ExtensionSetting> settings() {
        return List.of(
                ExtensionSetting.required("sellerId", "Codice venditore (Merchant Token)"),
                ExtensionSetting.required("clientId", "Client ID dell'app (LWA)"),
                ExtensionSetting.secret("clientSecret", "Client Secret dell'app (LWA)"),
                ExtensionSetting.secret("refreshToken", "Refresh token del venditore"),
                ExtensionSetting.optional("marketplaceId", "Codice del marketplace europeo, vuoto per l'Italia"));
    }

    @Override
    public ListingRef publish(ChannelItem item, ListingRef known, Map<String, String> configuration) {
        String asin = known.id() == null ? findAsin(item, configuration) : known.id();
        String marketplace = marketplace(configuration);
        Map<String, Object> attributes = new LinkedHashMap<>(offer(item, marketplace));
        attributes.put("condition_type", List.of(Map.of("value", "new_new", "marketplace_id", marketplace)));
        attributes.put("merchant_suggested_asin", List.of(Map.of("value", asin, "marketplace_id", marketplace)));
        accepted(send(
                HttpMethod.PUT,
                LISTINGS,
                Map.of("productType", "PRODUCT", "requirements", "LISTING_OFFER_ONLY", "attributes", attributes),
                configuration,
                seller(configuration),
                item.sku(),
                marketplace));
        return new ListingRef(asin, null);
    }

    private String findAsin(ChannelItem item, Map<String, String> configuration) {
        String code = item.gtin()
                .orElseThrow(() -> ChannelException.refused(
                        "Manca un codice a barre EAN valido: Amazon lo usa per trovare il prodotto"));
        JsonNode found = send(
                HttpMethod.GET,
                "/catalog/2022-04-01/items?identifiers={code}&identifiersType={type}&marketplaceIds={marketplace}",
                null,
                configuration,
                code,
                code.length() == 12 ? "UPC" : code.length() == 14 ? "GTIN" : "EAN",
                marketplace(configuration));
        String asin = found.path("items").path(0).path("asin").asString("");
        if (asin.isBlank()) {
            throw ChannelException.refused("Amazon non ha un prodotto con il codice a barre " + code);
        }
        return asin;
    }

    private static Map<String, Object> offer(ChannelItem item, String marketplace) {
        return Map.of(
                "purchasable_offer",
                List.of(Map.of(
                        "audience",
                        "ALL",
                        "currency",
                        item.currency(),
                        "marketplace_id",
                        marketplace,
                        "our_price",
                        List.of(Map.of(
                                "schedule",
                                List.of(Map.of("value_with_tax", item.price().setScale(2, RoundingMode.HALF_UP))))))),
                "fulfillment_availability",
                List.of(Map.of("fulfillment_channel_code", "DEFAULT", "quantity", item.quantity())));
    }

    @Override
    public void updateOffer(ChannelItem item, ListingRef known, Map<String, String> configuration) {
        String marketplace = marketplace(configuration);
        List<Map<String, Object>> patches = offer(item, marketplace).entrySet().stream()
                .map(attribute -> Map.of(
                        "op", "replace", "path", "/attributes/" + attribute.getKey(), "value", attribute.getValue()))
                .toList();
        accepted(send(
                HttpMethod.PATCH,
                LISTINGS,
                Map.of("productType", "PRODUCT", "patches", patches),
                configuration,
                seller(configuration),
                item.sku(),
                marketplace));
    }

    @Override
    public void withdraw(String sku, ListingRef known, Map<String, String> configuration) {
        accepted(send(
                HttpMethod.DELETE,
                LISTINGS,
                null,
                configuration,
                seller(configuration),
                sku,
                marketplace(configuration)));
    }

    /** Amazon risponde 200 anche quando rifiuta: l'esito e' nel corpo. */
    private static void accepted(JsonNode answer) {
        if (!"INVALID".equals(answer.path("status").asString(""))) {
            return;
        }
        for (JsonNode issue : answer.path("issues")) {
            if ("ERROR".equals(issue.path("severity").asString(""))) {
                throw ChannelException.refused(
                        "Amazon: " + issue.path("message").asString("offerta rifiutata"));
            }
        }
        throw ChannelException.refused("Amazon ha rifiutato l'offerta");
    }

    @Override
    public List<ExternalSale> sales(Instant since, Map<String, String> configuration) {
        List<ExternalSale> sales = new ArrayList<>();
        String path = "/orders/2026-01-01/orders?lastUpdatedAfter={since}&marketplaceIds={marketplace}"
                + "&maxResultsPerPage=100&includedData=FULFILLMENT";
        String next = "";
        for (int page = 0; page < MAX_PAGES; page++) {
            JsonNode answer = next.isBlank()
                    ? send(HttpMethod.GET, path, null, configuration, since, marketplace(configuration))
                    : send(
                            HttpMethod.GET,
                            path + "&paginationToken={token}",
                            null,
                            configuration,
                            since,
                            marketplace(configuration),
                            next);
            answer.path("orders").forEach(order -> sales.addAll(lines(order)));
            next = answer.path("pagination").path("nextToken").asString("");
            if (next.isBlank()) {
                break;
            }
        }
        return sales;
    }

    private static List<ExternalSale> lines(JsonNode order) {
        JsonNode fulfillment = order.path("fulfillment");
        if ("AMAZON".equals(fulfillment.path("fulfilledBy").asString(""))) {
            // Merce gia' nei magazzini di Amazon: non esce da quelli dell'azienda.
            return List.of();
        }
        boolean cancelled =
                "CANCELLED".equals(fulfillment.path("fulfillmentStatus").asString(""));
        Instant orderedAt =
                OffsetDateTime.parse(order.path("createdTime").asString()).toInstant();
        List<ExternalSale> lines = new ArrayList<>();
        for (JsonNode line : order.path("orderItems")) {
            lines.add(new ExternalSale(
                    order.path("orderId").asString(),
                    line.path("orderItemId").asString(),
                    line.path("product").path("sellerSku").asString(""),
                    line.path("quantityOrdered").asInt(),
                    orderedAt,
                    cancelled));
        }
        return lines;
    }

    private JsonNode send(
            HttpMethod method, String path, @Nullable Object body, Map<String, String> configuration, Object... parts) {
        String token = token(configuration);
        URI uri = UriComponentsBuilder.fromUriString(baseUrl + path)
                .encode()
                .buildAndExpand(parts)
                .toUri();
        return http.send(
                method,
                uri,
                headers -> {
                    headers.set("x-amz-access-token", token);
                    headers.set("x-amz-date", DATE.format(clock.instant()));
                    headers.set("User-Agent", "Orbita/1 (Language=Java)");
                },
                body == null ? null : http.tree(body));
    }

    private String token(Map<String, String> configuration) {
        String id = configuration.getOrDefault("clientId", "");
        String secret = configuration.getOrDefault("clientSecret", "");
        String refresh = configuration.getOrDefault("refreshToken", "");
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refresh);
        form.add("client_id", id);
        form.add("client_secret", secret);
        return http.token(URI.create(loginUrl), form, headers -> {}, String.join("|", id, secret, refresh));
    }

    private static String seller(Map<String, String> configuration) {
        return configuration.getOrDefault("sellerId", "");
    }

    private static String marketplace(Map<String, String> configuration) {
        String chosen = Strings.trimToNull(configuration.get("marketplaceId"));
        return chosen == null ? ITALY : chosen;
    }
}
