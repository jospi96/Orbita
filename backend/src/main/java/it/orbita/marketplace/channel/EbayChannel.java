package it.orbita.marketplace.channel;

import java.math.RoundingMode;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
import it.orbita.marketplace.util.Texts;
import it.orbita.shared.util.Strings;

/**
 * Inserzioni su eBay con la Inventory API: una per variante, a prezzo fisso e senza scadenza. L'azienda
 * collega il suo account sviluppatore e indica le sue regole di pagamento, spedizione e reso.
 */
@Component
class EbayChannel implements ListingChannel {

    static final String CODE = "MARKETPLACE_EBAY";
    static final String DEFAULT_MARKETPLACE = "EBAY_IT";
    private static final String SCOPES = "https://api.ebay.com/oauth/api_scope/sell.inventory"
            + " https://api.ebay.com/oauth/api_scope/sell.fulfillment.readonly";
    private static final int MAX_TITLE = 80;
    private static final int MAX_IMAGES = 24;
    private static final int MAX_DESCRIPTION = 4000;
    private static final int PAGE = 200;
    private static final int MAX_PAGES = 50;

    private final ChannelHttp http;
    private final String baseUrl;

    @Autowired
    EbayChannel(
            @Value("${orbita.marketplace.ebay.base-url:https://api.ebay.com}") String baseUrl,
            JsonMapper json,
            Clock clock) {
        this(ChannelHttp.builder(), baseUrl, json, clock);
    }

    EbayChannel(RestClient.Builder http, String baseUrl, JsonMapper json, Clock clock) {
        this.http = new ChannelHttp("eBay", http, json, clock);
        this.baseUrl = baseUrl;
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public String displayName() {
        return "eBay";
    }

    @Override
    public String description() {
        return "Pubblica i prodotti come inserzioni, tiene allineati prezzi e giacenze e scarica le vendite.";
    }

    @Override
    public List<ExtensionSetting> settings() {
        return List.of(
                ExtensionSetting.required("clientId", "App ID (Client ID) dell'account sviluppatore"),
                ExtensionSetting.secret("clientSecret", "Cert ID (Client Secret)"),
                ExtensionSetting.secret("refreshToken", "Refresh token del venditore"),
                ExtensionSetting.required("merchantLocationKey", "Codice della sede di spedizione"),
                ExtensionSetting.required("paymentPolicyId", "Id della regola di pagamento"),
                ExtensionSetting.required("fulfillmentPolicyId", "Id della regola di spedizione"),
                ExtensionSetting.required("returnPolicyId", "Id della regola di restituzione"),
                ExtensionSetting.required("categoryId", "Categoria eBay per i prodotti senza una loro"),
                ExtensionSetting.optional("marketplaceId", "Sito eBay, vuoto per " + DEFAULT_MARKETPLACE));
    }

    @Override
    public ListingRef publish(ChannelItem item, ListingRef known, Map<String, String> configuration) {
        send(HttpMethod.PUT, "/sell/inventory/v1/inventory_item/{sku}", inventoryItem(item), configuration, item.sku());
        Map<String, Object> offer = offer(item, configuration);
        String offerId = known.offerId() == null ? existingOffer(item.sku(), configuration) : known.offerId();
        if (offerId == null) {
            offerId = send(HttpMethod.POST, "/sell/inventory/v1/offer", offer, configuration)
                    .path("offerId")
                    .asString();
        } else {
            send(HttpMethod.PUT, "/sell/inventory/v1/offer/{id}", offer, configuration, offerId);
        }
        // Su un'offerta gia' pubblicata restituisce lo stesso numero di inserzione.
        String listingId = known.id() == null
                ? send(HttpMethod.POST, "/sell/inventory/v1/offer/{id}/publish", null, configuration, offerId)
                        .path("listingId")
                        .asString()
                : known.id();
        return new ListingRef(listingId, offerId);
    }

    private static Map<String, Object> inventoryItem(ChannelItem item) {
        Map<String, List<String>> aspects = new LinkedHashMap<>();
        if (item.brand() != null) {
            aspects.put("Marca", List.of(item.brand()));
        }
        item.options().forEach(option -> aspects.put(option.attribute(), List.of(option.value())));
        Map<String, Object> product = new LinkedHashMap<>();
        product.put("title", item.titleWithOptions(MAX_TITLE));
        product.put("description", Texts.cut(item.description(), MAX_DESCRIPTION));
        product.put("aspects", aspects);
        product.put("imageUrls", item.images().stream().limit(MAX_IMAGES).toList());
        item.gtin().ifPresent(code -> product.put(code.length() == 12 ? "upc" : "ean", List.of(code)));
        return Map.of(
                "condition",
                "NEW",
                "availability",
                Map.of("shipToLocationAvailability", Map.of("quantity", item.quantity())),
                "product",
                product);
    }

    private static Map<String, Object> offer(ChannelItem item, Map<String, String> configuration) {
        Map<String, Object> offer = new LinkedHashMap<>();
        offer.put("sku", item.sku());
        offer.put("marketplaceId", marketplace(configuration));
        offer.put("format", "FIXED_PRICE");
        offer.put("listingDuration", "GTC");
        offer.put("availableQuantity", item.quantity());
        offer.put("categoryId", item.category() == null ? configuration.get("categoryId") : item.category());
        offer.put("listingDescription", Texts.cut(item.description(), MAX_DESCRIPTION));
        offer.put("merchantLocationKey", configuration.get("merchantLocationKey"));
        offer.put("pricingSummary", Map.of("price", price(item)));
        offer.put(
                "listingPolicies",
                Map.of(
                        "paymentPolicyId", configuration.get("paymentPolicyId"),
                        "fulfillmentPolicyId", configuration.get("fulfillmentPolicyId"),
                        "returnPolicyId", configuration.get("returnPolicyId")));
        return offer;
    }

    private static Map<String, String> price(ChannelItem item) {
        return Map.of(
                "value", item.price().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                "currency", item.currency());
    }

    /** Offerta gia' creata per questo codice, es. da un giro interrotto a meta'. */
    private @Nullable String existingOffer(String sku, Map<String, String> configuration) {
        try {
            JsonNode found = send(
                    HttpMethod.GET,
                    "/sell/inventory/v1/offer?sku={sku}&marketplace_id={marketplace}",
                    null,
                    configuration,
                    sku,
                    marketplace(configuration));
            String id = found.path("offers").path(0).path("offerId").asString("");
            return id.isBlank() ? null : id;
        } catch (ChannelException e) {
            if (e.isUnavailable()) {
                throw e;
            }
            // eBay risponde con un errore quando non ce ne sono.
            return null;
        }
    }

    @Override
    public void updateOffer(ChannelItem item, ListingRef known, Map<String, String> configuration) {
        Map<String, Object> request = Map.of(
                "sku", item.sku(),
                "shipToLocationAvailability", Map.of("quantity", item.quantity()),
                "offers",
                        List.of(Map.of(
                                "offerId", String.valueOf(known.offerId()),
                                "availableQuantity", item.quantity(),
                                "price", price(item))));
        JsonNode answer = send(
                        HttpMethod.POST,
                        "/sell/inventory/v1/bulk_update_price_quantity",
                        Map.of("requests", List.of(request)),
                        configuration)
                .path("responses")
                .path(0);
        // La chiamata riesce anche quando il singolo articolo e' rifiutato.
        if (answer.path("statusCode").asInt(200) >= 400) {
            throw ChannelException.refused(
                    "eBay: " + answer.path("errors").path(0).path("message").asString("aggiornamento rifiutato"));
        }
    }

    @Override
    public void withdraw(String sku, ListingRef known, Map<String, String> configuration) {
        send(HttpMethod.POST, "/sell/inventory/v1/offer/{id}/withdraw", null, configuration, known.offerId());
    }

    @Override
    public List<ExternalSale> sales(Instant since, Map<String, String> configuration) {
        List<ExternalSale> sales = new ArrayList<>();
        String filter = "lastmodifieddate:[" + since.truncatedTo(ChronoUnit.MILLIS) + "..]";
        for (int page = 0; page < MAX_PAGES; page++) {
            JsonNode answer = send(
                    HttpMethod.GET,
                    "/sell/fulfillment/v1/order?filter={filter}&limit={limit}&offset={offset}",
                    null,
                    configuration,
                    filter,
                    PAGE,
                    page * PAGE);
            for (JsonNode order : answer.path("orders")) {
                boolean cancelled = "CANCELED"
                        .equals(order.path("cancelStatus").path("cancelState").asString(""));
                Instant orderedAt = Instant.parse(order.path("creationDate").asString());
                for (JsonNode line : order.path("lineItems")) {
                    sales.add(new ExternalSale(
                            order.path("orderId").asString(),
                            line.path("lineItemId").asString(),
                            line.path("sku").asString(""),
                            line.path("quantity").asInt(),
                            orderedAt,
                            cancelled));
                }
            }
            if ((page + 1) * PAGE >= answer.path("total").asInt(0)) {
                break;
            }
        }
        return sales;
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
                    headers.setBearerAuth(token);
                    headers.set("Content-Language", language(configuration));
                    headers.set("Accept-Language", language(configuration));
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
        form.add("scope", SCOPES);
        return http.token(
                URI.create(baseUrl + "/identity/v1/oauth2/token"),
                form,
                headers -> headers.setBasicAuth(id, secret),
                String.join("|", id, secret, refresh));
    }

    private static String marketplace(Map<String, String> configuration) {
        String chosen = Strings.trimToNull(configuration.get("marketplaceId"));
        return chosen == null ? DEFAULT_MARKETPLACE : chosen;
    }

    private static String language(Map<String, String> configuration) {
        return switch (marketplace(configuration)) {
            case "EBAY_IT" -> "it-IT";
            case "EBAY_FR" -> "fr-FR";
            case "EBAY_DE" -> "de-DE";
            case "EBAY_ES" -> "es-ES";
            case "EBAY_GB" -> "en-GB";
            default -> "en-US";
        };
    }
}
