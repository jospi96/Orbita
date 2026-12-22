package it.orbita.support;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.inventory.dto.MovementRequest;
import it.orbita.inventory.dto.StockPolicyRequest;
import it.orbita.inventory.dto.WarehouseRequest;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static it.orbita.support.ShopScenario.ADMIN;
import static it.orbita.support.ShopScenario.SHOP;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Un'azienda con il negozio online aperto e una maglietta in vendita, usata attraverso le API vere. */
public final class ShopScenario {

    public static final String CATALOG = "/api/v1/catalog";
    public static final String ADMIN = "/api/v1/shop-admin";
    public static final String SHOP = "/api/v1/shop";

    public final MockMvc mvc;
    public final JsonMapper json;
    public final UUID tenant;
    public final String domain;
    public RequestPostProcessor staff;
    public UUID storefront;
    public UUID product;
    public UUID tshirt;
    public UUID warehouse;
    public UUID shippingRate;
    public UUID pickupPoint;

    private ShopScenario(MockMvc mvc, JsonMapper json, UUID tenant) {
        this.mvc = mvc;
        this.json = json;
        this.tenant = tenant;
        this.domain = "negozio-" + UUID.randomUUID() + ".example";
        this.staff = TestTokens.staffOf(
                tenant,
                "PRODUCTS_MANAGE",
                "STOREFRONT_MANAGE",
                "ORDERS_MANAGE",
                "QUOTES_MANAGE",
                "DISCOUNTS_MANAGE",
                "EXTENSIONS_MANAGE",
                "INVENTORY_MANAGE",
                "INVOICES_READ",
                "INVOICES_MANAGE",
                "REPORTS_VIEW",
                "MARKETING_MANAGE",
                "INTEGRATIONS_MANAGE");
    }

    /** Maglietta da 20 euro (30 pezzi), spedizione in Italia a 5,90, un punto di ritiro, bonifico e contrassegno. */
    public static ShopScenario create(MockMvc mvc, JsonMapper json, TenantService tenants) throws Exception {
        UUID tenant = tenants.create(new CreateTenantRequest(
                        "Negozio " + UUID.randomUUID(),
                        Sector.RETAIL,
                        Set.of(ModuleCode.ECOMMERCE, ModuleCode.MARKETING)))
                .id();
        ShopScenario shop = new ShopScenario(mvc, json, tenant);
        shop.staff(put(CATALOG + "/settings"), "{\"defaultLanguage\":\"it\",\"languages\":[\"it\"]}")
                .andExpect(status().isOk());
        shop.storefront = shop.id(shop.staff(post(ADMIN + "/storefronts"), """
                {"name":"Abbigliamento","active":true,"basePath":"shop","defaultLanguage":"it",
                 "languages":["it"],"defaultCurrency":"EUR","currencies":["EUR"],"companyName":"Moda S.r.l."}
                """));
        shop.staff(post(ADMIN + "/storefronts/" + shop.storefront + "/domains"), "{\"domain\":\"" + shop.domain + "\"}")
                .andExpect(status().isCreated());
        shop.product = shop.id(shop.staff(post(CATALOG + "/products"), """
                {"code":"TSHIRT","type":"PHYSICAL","vatRate":22,"price":20,
                 "translations":[{"language":"it","title":"Maglietta"}]}
                """));
        shop.tshirt = UUID.fromString(shop.read(shop.staff(get(CATALOG + "/products/" + shop.product), ""))
                .get("variants")
                .get(0)
                .get("id")
                .asString());
        shop.staff(put(CATALOG + "/products/" + shop.product + "/status"), "{\"status\":\"PUBLISHED\"}")
                .andExpect(status().isOk());
        shop.shippingRate = UUID.fromString(
                shop.read(shop.staff(post(ADMIN + "/shipping-zones"), """
                                {"name":"Tutti","position":1,"allOtherCountries":true,"active":true,
                                 "countries":[],
                                 "rates":[{"name":"Standard","basis":"FLAT","price":5.90,"position":1,"active":true}]}
                                """).andExpect(status().isCreated()))
                        .get("rates")
                        .get(0)
                        .get("id")
                        .asString());
        shop.staff(put("/api/v1/extensions/PAYMENT_BANK_TRANSFER"), """
                        {"enabled":true,"settings":{"beneficiary":"Moda S.r.l.","iban":"IT60X0542811101000000123456"}}
                        """).andExpect(status().isOk());
        shop.staff(put("/api/v1/extensions/PAYMENT_CASH_ON_DELIVERY"), "{\"enabled\":true,\"settings\":{}}")
                .andExpect(status().isOk());
        return shop;
    }

    /** Carica la maglietta e apre un punto di ritiro nel magazzino. */
    public ShopScenario stocked(WarehouseService warehouses, StockService stock, int pieces, List<String> serials)
            throws Exception {
        inTenant(() -> {
            warehouse = warehouses
                    .create(new WarehouseRequest("Centrale", null, true, 1, true))
                    .id();
            stock.updatePolicy(product, new StockPolicyRequest(true, false, false, false, !serials.isEmpty()));
            stock.record(new MovementRequest(
                    MovementType.RECEIPT,
                    warehouse,
                    tshirt,
                    pieces,
                    new BigDecimal("8"),
                    null,
                    null,
                    null,
                    serials.isEmpty() ? null : serials));
            return null;
        });
        pickupPoint = id(staff(post(ADMIN + "/pickup-points"), """
                {"warehouseId":"%s","name":"Ritiro Milano","address":"Via Roma 1, Milano","fee":0,
                 "position":1,"active":true}
                """.formatted(warehouse)));
        return this;
    }

    public <T> T inTenant(Supplier<T> action) {
        return TenantContext.callAs(tenant, action);
    }

    /** Ordine spedito in Italia di {@code quantity} magliette. */
    public JsonNode order(String email, int quantity, String paymentMethod) throws Exception {
        return order(email, quantity, paymentMethod, "", null);
    }

    /**
     * @param extra campi in piu' del corpo, con la virgola davanti (es. la fattura)
     * @param session sessione dell'account cliente, o nullo
     */
    public JsonNode order(String email, int quantity, String paymentMethod, String extra, String session)
            throws Exception {
        String cart = checkout(quantity);
        MockHttpServletRequestBuilder request = post(SHOP + "/carts/" + cart + "/orders");
        if (session != null) {
            request.header("X-Shop-Account", session);
        }
        String body = """
                {"email":"%s","firstName":"Anna","lastName":"Rossi","deliveryMethod":"SHIPPING",
                 "shippingAddress":{"line":"Via Po 1","postalCode":"10100","city":"Torino","province":"TO","country":"IT"},
                 "shippingRateId":"%s","paymentMethod":"%s","termsAccepted":true,
                 "returnUrl":"https://%s/shop/order/{token}"%s}
                """.formatted(email, shippingRate, paymentMethod, domain, extra);
        return read(customer(request, body).andExpect(status().isCreated()));
    }

    public JsonNode paidOrder(String email, int quantity, String extra) throws Exception {
        JsonNode order = order(email, quantity, "PAYMENT_BANK_TRANSFER", extra, null);
        staff(post(ADMIN + "/orders/" + order.get("id").asString() + "/payment"), "")
                .andExpect(status().isOk());
        return order;
    }

    public String cart(int quantity) throws Exception {
        String token = read(customer(post(SHOP + "/carts"), "{}").andExpect(status().isCreated()))
                .get("token")
                .asString();
        customer(put(SHOP + "/carts/" + token + "/lines/" + tshirt), "{\"quantity\":" + quantity + "}")
                .andExpect(status().isOk());
        return token;
    }

    public String checkout(int quantity) throws Exception {
        String token = cart(quantity);
        customer(post(SHOP + "/carts/" + token + "/checkout"), "").andExpect(status().isOk());
        return token;
    }

    /** Chiamata del back office. */
    public ResultActions staff(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(
                request.with(staff).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /** Chiamata anonima dal dominio del negozio. */
    public ResultActions customer(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.header("X-Shop-Domain", domain)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    public JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    public UUID id(ResultActions result) throws Exception {
        return UUID.fromString(read(result).get("id").asString());
    }
}
