package it.orbita.product;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Catalogo attraverso le API vere, in un'azienda di commercio creata per ogni test. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductCatalogIntegrationTest {

    private static final String API = "/api/v1/catalog";

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    TenantService tenants;

    private RequestPostProcessor manager;

    @BeforeEach
    void createShop() throws Exception {
        UUID shop = tenants.create(new CreateTenantRequest(
                        "Negozio " + UUID.randomUUID(), Sector.RETAIL, Set.of(ModuleCode.ECOMMERCE)))
                .id();
        manager = TestTokens.staffOf(shop, "PRODUCTS_MANAGE");
        call(put(API + "/settings"), "{\"defaultLanguage\":\"it\",\"languages\":[\"it\",\"en\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.languages[0]").value("it"));
    }

    @Test
    void productWithAttributesGetsOneVariantPerCombinationAndCanBePublished() throws Exception {
        UUID brand = id(call(post(API + "/brands"), "{\"name\":\"Orbita Wear\"}"));
        UUID size = id(call(post(API + "/attributes"), "{\"name\":\"Taglia\",\"sortOrder\":1}"));
        UUID s = id(call(post(API + "/attributes/" + size + "/values"), "{\"value\":\"S\",\"sortOrder\":1}"));
        UUID m = id(call(post(API + "/attributes/" + size + "/values"), "{\"value\":\"M\",\"sortOrder\":2}"));
        UUID color = id(call(post(API + "/attributes"), "{\"name\":\"Colore\",\"sortOrder\":2}"));
        UUID red = id(call(post(API + "/attributes/" + color + "/values"), "{\"value\":\"Rosso\",\"sortOrder\":1}"));
        UUID blue = id(call(post(API + "/attributes/" + color + "/values"), "{\"value\":\"Blu\",\"sortOrder\":2}"));
        UUID clothing = id(call(post(API + "/categories"), "{\"name\":\"Abbigliamento\",\"sortOrder\":1}"));
        UUID tshirts = id(call(
                post(API + "/categories"), "{\"name\":\"T-shirt\",\"parentId\":\"" + clothing + "\",\"sortOrder\":1}"));

        UUID product = id(call(post(API + "/products"), """
                        {"code":"TSHIRT","type":"PHYSICAL","brandId":"%s","vatRate":22,
                         "categoryIds":["%s"],
                         "translations":[{"language":"it","title":"Maglietta"},{"language":"en","title":"T-shirt"}]}
                        """.formatted(brand, tshirts))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.variants", hasSize(0))));

        call(put(API + "/products/" + product + "/status"), "{\"status\":\"PUBLISHED\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PRODUCT_NOT_PUBLISHABLE"));

        call(post(API + "/products/" + product + "/variants/generate"), """
                        {"price":19.90,"attributes":[
                          {"attributeId":"%s","valueIds":["%s","%s"]},
                          {"attributeId":"%s","valueIds":["%s","%s"]}]}
                        """.formatted(size, s, m, color, red, blue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants", hasSize(4)))
                .andExpect(jsonPath("$.variants[*].code")
                        .value(containsInAnyOrder("TSHIRT-S-ROSSO", "TSHIRT-S-BLU", "TSHIRT-M-ROSSO", "TSHIRT-M-BLU")))
                .andExpect(jsonPath("$.variants[0].values", hasSize(2)));

        call(put(API + "/products/" + product + "/status"), "{\"status\":\"PUBLISHED\"}")
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        mvc.perform(get(API + "/products").param("q", "magli").with(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Maglietta"))
                .andExpect(jsonPath("$.items[0].variantCount").value(4))
                .andExpect(jsonPath("$.items[0].minPrice").value(19.90));
        mvc.perform(get(API + "/products")
                        .param("categoryId", tshirts.toString())
                        .with(manager))
                .andExpect(jsonPath("$.total").value(1));
        mvc.perform(get(API + "/categories").with(manager))
                .andExpect(jsonPath("$[1].path").value("Abbigliamento > T-shirt"));
    }

    @Test
    void variantCodeIsUniqueWithinABrandButNotAcrossBrands() throws Exception {
        UUID first = id(call(post(API + "/brands"), "{\"name\":\"Primo\"}"));
        UUID second = id(call(post(API + "/brands"), "{\"name\":\"Secondo\"}"));
        UUID p1 = id(call(post(API + "/products"), product("P1", first)));
        UUID p2 = id(call(post(API + "/products"), product("P2", first)));
        UUID p3 = id(call(post(API + "/products"), product("P3", second)));
        String variant = "{\"code\":\"ABC-1\",\"price\":10}";

        call(post(API + "/products/" + p1 + "/variants"), variant).andExpect(status().isCreated());
        call(post(API + "/products/" + p2 + "/variants"), variant)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRODUCT_DUPLICATE_CODE"));
        call(post(API + "/products/" + p3 + "/variants"), variant).andExpect(status().isCreated());
    }

    @Test
    void translationsMustUseEnabledLanguagesAndIncludeTheDefaultOne() throws Exception {
        call(post(API + "/products"), """
                        {"code":"X1","type":"VIRTUAL","vatRate":22,"translations":[{"language":"de","title":"Buch"}]}
                        """)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PRODUCT_LANGUAGE_NOT_ENABLED"));
        call(post(API + "/products"), """
                        {"code":"X2","type":"VIRTUAL","vatRate":22,"translations":[{"language":"en","title":"Book"}]}
                        """)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PRODUCT_DEFAULT_TRANSLATION_REQUIRED"));
    }

    @Test
    void aCategoryCannotBeMovedInsideItsOwnChild() throws Exception {
        UUID parent = id(call(post(API + "/categories"), "{\"name\":\"Casa\",\"sortOrder\":1}"));
        UUID child = id(call(
                post(API + "/categories"), "{\"name\":\"Cucina\",\"parentId\":\"" + parent + "\",\"sortOrder\":1}"));

        call(put(API + "/categories/" + parent), "{\"name\":\"Casa\",\"parentId\":\"" + child + "\",\"sortOrder\":1}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PRODUCT_INVALID_CATEGORY_PARENT"));
    }

    @Test
    void catalogRequiresThePermission() throws Exception {
        mvc.perform(get(API + "/products").with(TestTokens.staff("CUSTOMERS_READ")))
                .andExpect(status().isForbidden());
        mvc.perform(get(API + "/products")).andExpect(status().is4xxClientError());
    }

    private static String product(String code, UUID brand) {
        return """
                {"code":"%s","type":"PHYSICAL","brandId":"%s","vatRate":22,
                 "translations":[{"language":"it","title":"Prodotto %s"}]}
                """.formatted(code, brand, code);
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
