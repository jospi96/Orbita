package it.orbita.ecommerce;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.ecommerce.service.ExchangeRateService;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Vetrina e carrello attraverso le API vere: da un'azienda con insegna e dominio, senza account. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StorefrontIntegrationTest {

    private static final String CATALOG = "/api/v1/catalog";
    private static final String ADMIN = "/api/v1/shop-admin";
    private static final String SHOP = "/api/v1/shop";

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    TenantService tenants;

    @Autowired
    ExchangeRateService rates;

    private RequestPostProcessor manager;
    private String domain;
    private UUID storefront;
    private UUID category;

    @BeforeEach
    void createShop() throws Exception {
        rates.store(Map.of("USD", new BigDecimal("1.10")), LocalDate.of(2026, 12, 19), "TEST");
        UUID shop = tenants.create(new CreateTenantRequest(
                        "Negozio " + UUID.randomUUID(), Sector.RETAIL, Set.of(ModuleCode.ECOMMERCE)))
                .id();
        manager = TestTokens.staffOf(shop, "PRODUCTS_MANAGE", "STOREFRONT_MANAGE");
        domain = "negozio-" + UUID.randomUUID() + ".example";

        call(put(CATALOG + "/settings"), "{\"defaultLanguage\":\"it\",\"languages\":[\"it\",\"en\"]}")
                .andExpect(status().isOk());
        category = id(call(post(CATALOG + "/categories"), "{\"name\":\"Libri\",\"sortOrder\":1}"));
        storefront = id(call(post(ADMIN + "/storefronts"), """
                        {"name":"Libreria","active":true,"basePath":"shop","defaultLanguage":"it",
                         "languages":["it","en"],"defaultCurrency":"EUR","currencies":["EUR","USD"],
                         "companyName":"Libreria S.r.l.","vatId":"IT01234567890","email":"info@libreria.example"}
                        """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.languages[0]").value("it")));
        call(
                        post(ADMIN + "/storefronts/" + storefront + "/domains"),
                        "{\"domain\":\"https://" + domain.toUpperCase() + "/shop\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.domains[0]").value(domain));
    }

    @Test
    void shopIsReadableWithoutAccountAndShowsMenuFooterAndTestimonials() throws Exception {
        call(put(ADMIN + "/storefronts/" + storefront + "/menu"), """
                        [{"type":"HOME","labels":{"it":"Home"},"children":[]},
                         {"type":"CATEGORY","targetId":"%s","labels":{"it":"Libri","en":"Books"},"children":[]}]
                        """.formatted(category))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        call(post(ADMIN + "/storefronts/" + storefront + "/testimonials"), """
                        {"author":"Anna","body":"Ottimo servizio","rating":5,"position":1,"active":true}
                        """).andExpect(status().isCreated());

        mvc.perform(get(SHOP + "/storefront").header("X-Shop-Domain", domain))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Libreria"))
                .andExpect(jsonPath("$.footer.companyName").value("Libreria S.r.l."))
                .andExpect(jsonPath("$.footer.vatId").value("IT01234567890"))
                .andExpect(jsonPath("$.menu[1].label").value("Libri"))
                .andExpect(jsonPath("$.menu[1].path").value("c/" + category + "/libri"))
                .andExpect(jsonPath("$.testimonials[0].author").value("Anna"))
                .andExpect(jsonPath("$.currencies[1]").value("USD"));
        mvc.perform(get(SHOP + "/storefront").header("X-Shop-Domain", domain).param("language", "en"))
                .andExpect(jsonPath("$.menu[1].label").value("Books"))
                // Le opinioni senza lingua valgono per tutte le lingue.
                .andExpect(jsonPath("$.testimonials", hasSize(1)));
    }

    @Test
    void searchFindsProductsByTitleOrBrand() throws Exception {
        UUID brand = id(call(post(CATALOG + "/brands"), "{\"name\":\"Seta Viva\"}"));
        UUID shampoo = id(call(post(CATALOG + "/products"), """
                        {"code":"SHAMPOO","type":"PHYSICAL","vatRate":22,"price":8,"brandId":"%s",
                         "translations":[{"language":"it","title":"Shampoo nutriente"}]}
                        """.formatted(brand)));
        call(put(CATALOG + "/products/" + shampoo + "/status"), "{\"status\":\"PUBLISHED\"}")
                .andExpect(status().isOk());
        virtual("GUIDA", "Guida ai capelli", "10.00", "PUBLISHED");

        for (var search : Map.of(
                        "seta v", "SHAMPOO", "nutri", "SHAMPOO", "Shampoo  seta viva", "SHAMPOO", "guida", "GUIDA")
                .entrySet()) {
            mvc.perform(get(SHOP + "/products").header("X-Shop-Domain", domain).param("q", search.getKey()))
                    .andExpect(jsonPath("$.items", hasSize(1)))
                    .andExpect(jsonPath("$.items[0].code").value(search.getValue()));
        }
        // Le parole devono esserci tutte, nello stesso prodotto.
        mvc.perform(get(SHOP + "/products").header("X-Shop-Domain", domain).param("q", "seta guida"))
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void heroImageReplacesTheNameOnTheHomeUntilRemoved() throws Exception {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        mvc.perform(get(SHOP + "/storefront").header("X-Shop-Domain", domain))
                .andExpect(jsonPath("$.heroImageUrl").doesNotExist());

        String url = json.readTree(mvc.perform(multipart(ADMIN + "/storefronts/" + storefront + "/hero-image")
                                .file(new MockMultipartFile("file", "insegna.png", "image/png", png))
                                .with(manager))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .get("heroImageUrl")
                .asString();
        mvc.perform(get(SHOP + "/storefront").header("X-Shop-Domain", domain))
                .andExpect(jsonPath("$.heroImageUrl").value(url));
        mvc.perform(get(url)).andExpect(status().isOk());

        mvc.perform(multipart(ADMIN + "/storefronts/" + storefront + "/hero-image")
                        .file(new MockMultipartFile("file", "finta.png", "image/png", "<svg/>".getBytes()))
                        .with(manager))
                .andExpect(status().isUnsupportedMediaType());

        mvc.perform(delete(ADMIN + "/storefronts/" + storefront + "/hero-image").with(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.heroImageUrl").doesNotExist());
        mvc.perform(get(SHOP + "/storefront").header("X-Shop-Domain", domain))
                .andExpect(jsonPath("$.heroImageUrl").doesNotExist());
    }

    @Test
    void domainsAreUniqueAcrossTheInstallation() throws Exception {
        call(post(ADMIN + "/storefronts/" + storefront + "/domains"), "{\"domain\":\"" + domain + "\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SHOP_DOMAIN_TAKEN"));
        call(post(ADMIN + "/storefronts/" + storefront + "/domains"), "{\"domain\":\"non valido!\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_INVALID_DOMAIN"));
    }

    @Test
    void onlyPublishedProductsAppearAndPricesFollowTheCurrency() throws Exception {
        UUID book = virtual("BOOK", "Il libro", "10.00", "PUBLISHED");
        virtual("LOCALONLY", "Solo in negozio", "5.00", "LOCAL");
        virtual("HIDDEN", "Bozza", "5.00", "DRAFT");

        mvc.perform(get(SHOP + "/products").header("X-Shop-Domain", domain))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].code").value("BOOK"))
                .andExpect(jsonPath("$.items[0].priceFrom.amount").value(10.00))
                .andExpect(jsonPath("$.items[0].variants[0].availability").value("IN_STOCK"));
        mvc.perform(get(SHOP + "/products").header("X-Shop-Domain", domain).param("currency", "USD"))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.items[0].priceFrom.amount").value(11.00));

        // Un prezzo fissato a mano vince sul cambio del giorno.
        UUID variant = variantOf(book);
        call(put(CATALOG + "/variants/" + variant + "/prices"), "{\"USD\":12.90}")
                .andExpect(status().isOk());
        mvc.perform(get(SHOP + "/products/BOOK").header("X-Shop-Domain", domain).param("currency", "USD"))
                .andExpect(jsonPath("$.variants[0].price.amount").value(12.90));
        mvc.perform(get(SHOP + "/products/LOCALONLY").header("X-Shop-Domain", domain))
                .andExpect(status().isNotFound());

        // Filtro di prezzo nella valuta scelta: 12,90 USD sono circa 11,73 EUR.
        mvc.perform(get(SHOP + "/products")
                        .header("X-Shop-Domain", domain)
                        .param("currency", "USD")
                        .param("maxPrice", "5"))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void guestCartKeepsLinesAndRejectsWhatCannotBeSold() throws Exception {
        UUID book = virtual("BOOK2", "Altro libro", "10.00", "PUBLISHED");
        UUID variant = variantOf(book);
        UUID physical = id(call(post(CATALOG + "/products"), """
                        {"code":"FISICO","type":"PHYSICAL","vatRate":22,"price":8,
                         "translations":[{"language":"it","title":"Senza giacenza"}]}
                        """));
        call(put(CATALOG + "/products/" + physical + "/status"), "{\"status\":\"PUBLISHED\"}")
                .andExpect(status().isOk());

        String token = json.readTree(mvc.perform(post(SHOP + "/carts")
                                .header("X-Shop-Domain", domain)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"currency\":\"USD\"}"))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.currency").value("USD"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .get("token")
                .asString();

        mvc.perform(put(SHOP + "/carts/" + token + "/lines/" + variant)
                        .header("X-Shop-Domain", domain)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemCount").value(3))
                .andExpect(jsonPath("$.lines[0].lineTotal.amount").value(33.00))
                .andExpect(jsonPath("$.subtotal.amount").value(33.00));

        // Il fisico non ha giacenza: non si puo' mettere nel carrello.
        mvc.perform(put(SHOP + "/carts/" + token + "/lines/" + variantOf(physical))
                        .header("X-Shop-Domain", domain)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SHOP_INSUFFICIENT_STOCK"));

        mvc.perform(get(SHOP + "/carts/" + token).header("X-Shop-Domain", domain))
                .andExpect(jsonPath("$.lines", hasSize(1)));
        mvc.perform(delete(SHOP + "/carts/" + token + "/lines/" + variant).header("X-Shop-Domain", domain))
                .andExpect(jsonPath("$.lines", hasSize(0)))
                .andExpect(jsonPath("$.itemCount").value(0));
        mvc.perform(get(SHOP + "/carts/sconosciuto").header("X-Shop-Domain", domain))
                .andExpect(status().isNotFound());
    }

    @Test
    void menuRejectsMissingDefaultLabelAndUnsafeLinks() throws Exception {
        call(put(ADMIN + "/storefronts/" + storefront + "/menu"), """
                        [{"type":"HOME","labels":{"en":"Home"},"children":[]}]
                        """)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_INVALID_MENU"));
        call(put(ADMIN + "/storefronts/" + storefront + "/menu"), """
                        [{"type":"LINK","url":"javascript:alert(1)","labels":{"it":"X"},"children":[]}]
                        """).andExpect(status().isUnprocessableContent());
    }

    @Test
    void adminApiRequiresThePermission() throws Exception {
        mvc.perform(get(ADMIN + "/storefronts").with(TestTokens.staff("PRODUCTS_MANAGE")))
                .andExpect(status().isForbidden());
    }

    private UUID virtual(String code, String title, String price, String status) throws Exception {
        UUID product = id(call(post(CATALOG + "/products"), """
                        {"code":"%s","type":"VIRTUAL","vatRate":22,"price":%s,"categoryIds":["%s"],
                         "translations":[{"language":"it","title":"%s"}]}
                        """.formatted(code, price, category, title)));
        call(put(CATALOG + "/products/" + product + "/status"), "{\"status\":\"" + status + "\"}")
                .andExpect(status().isOk());
        return product;
    }

    private UUID variantOf(UUID product) throws Exception {
        JsonNode node =
                json.readTree(mvc.perform(get(CATALOG + "/products/" + product).with(manager))
                        .andReturn()
                        .getResponse()
                        .getContentAsString());
        return UUID.fromString(node.get("variants").get(0).get("id").asString());
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(
                request.with(manager).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private UUID id(ResultActions result) throws Exception {
        JsonNode node = json.readTree(result.andReturn().getResponse().getContentAsString());
        return UUID.fromString(node.get("id").asString());
    }
}
