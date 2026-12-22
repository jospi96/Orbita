package it.orbita.ecommerce;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.ecommerce.dto.RefundBillingData;
import it.orbita.ecommerce.service.OrderBillingService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.support.ShopScenario;
import it.orbita.tenant.service.TenantService;

import static it.orbita.support.ShopScenario.ADMIN;
import static it.orbita.support.ShopScenario.SHOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Regole IVA per paese: il totale pagato non cambia, cambia la parte di IVA. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VatRulesIntegrationTest {

    private static final String RULES = """
            [{"country":"DE","consumerTreatment":"DESTINATION","standardRate":19,"reducedRate":7,
              "businessTreatment":"EXEMPT","businessNature":"N3.2","businessNote":"Art. 41 DL 331/93"},
             {"country":null,"consumerTreatment":"EXEMPT","consumerNature":"N3.1",
              "businessTreatment":"EXEMPT","businessNature":"N3.1"}]
            """;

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
    OrderBillingService billing;

    private ShopScenario shop;

    @BeforeEach
    void createShop() throws Exception {
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 20, List.of());
        shop.staff(put(ADMIN + "/vat-rules"), RULES)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].country").value("DE"))
                .andExpect(jsonPath("$[1].country").value(nullValue()));
    }

    @Test
    void theQuoteFollowsCountryAndKindOfCustomer() throws Exception {
        String cart = shop.checkout(1);

        // 25,90 euro in ogni caso: 22% in Italia, 19% ai privati tedeschi, niente ad aziende UE ed extra UE.
        quote(cart, "IT", null)
                .andExpect(jsonPath("$.total.amount").value(25.90))
                .andExpect(jsonPath("$.vatTotal.amount").value(4.67));
        quote(cart, "DE", null)
                .andExpect(jsonPath("$.total.amount").value(25.90))
                .andExpect(jsonPath("$.vat[0].rate").value(19.00))
                .andExpect(jsonPath("$.vatTotal.amount").value(4.14));
        quote(cart, "DE", "de 123456789").andExpect(jsonPath("$.vat").isEmpty());
        quote(cart, "DE", "FR12345678901")
                .andExpect(jsonPath("$.vatTotal.amount").value(4.14));
        quote(cart, "US", null)
                .andExpect(jsonPath("$.total.amount").value(25.90))
                .andExpect(jsonPath("$.vatTotal.amount").value(0));
    }

    @Test
    void refundsKeepTheVatSplitAndNeverExceedTheOrder() throws Exception {
        JsonNode order = shop.paidOrder("anna@example.com", 2, "");
        UUID id = UUID.fromString(order.get("id").asString());
        String refunds = ADMIN + "/orders/" + id + "/refunds";
        shop.staff(post(refunds), "{\"amount\":10}").andExpect(status().isOk());
        shop.staff(post(refunds), "{\"amount\":35.90}").andExpect(status().isOk());

        List<RefundBillingData> refunded = shop.inTenant(() -> billing.refunds(id));

        assertThat(refunded).hasSize(2);
        assertThat(refunded.get(0).vat()).singleElement().satisfies(vat -> {
            assertThat(vat.gross()).isEqualByComparingTo("10");
            assertThat(vat.vat()).isEqualByComparingTo("1.80");
        });
        assertThat(refunded.get(1).vat())
                .singleElement()
                .satisfies(vat -> assertThat(vat.gross()).isEqualByComparingTo("35.90"));
    }

    @Test
    void refusesIncompleteRules() throws Exception {
        refused("[{\"country\":\"IT\",\"consumerTreatment\":\"DOMESTIC\",\"businessTreatment\":\"DOMESTIC\"}]");
        refused("[{\"country\":\"FR\",\"consumerTreatment\":\"DESTINATION\",\"businessTreatment\":\"DOMESTIC\"}]");
        refused("[{\"country\":\"FR\",\"consumerTreatment\":\"EXEMPT\",\"businessTreatment\":\"DOMESTIC\"}]");
        String france = "{\"country\":\"FR\",\"consumerTreatment\":\"DOMESTIC\",\"businessTreatment\":\"DOMESTIC\"}";
        refused("[" + france + "," + france + "]");
        shop.staff(get(ADMIN + "/vat-rules"), "")
                .andExpect(jsonPath("$.length()").value(2));
    }

    private void refused(String rules) throws Exception {
        shop.staff(put(ADMIN + "/vat-rules"), rules)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_INVALID_VAT_RULE"));
    }

    private ResultActions quote(String cart, String country, String vatId) throws Exception {
        return shop.customer(
                        post(SHOP + "/carts/" + cart + "/checkout/quote"),
                        "{\"deliveryMethod\":\"SHIPPING\",\"country\":\"%s\",\"vatId\":%s}"
                                .formatted(country, vatId == null ? "null" : "\"" + vatId + "\""))
                .andExpect(status().isOk());
    }
}
