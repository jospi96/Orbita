package it.orbita.ecommerce;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.support.MovableClock;
import it.orbita.support.ShopScenario;
import it.orbita.tenant.service.TenantService;

import static it.orbita.support.ShopScenario.ADMIN;
import static it.orbita.support.ShopScenario.SHOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Il cliente annulla da solo il suo ordine: entro il tempo concesso e solo se non e' spedito. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(MovableClock.Config.class)
class CustomerCancelIntegrationTest {

    private static final String ACCOUNT = SHOP + "/account";

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    MovableClock clock;

    @Autowired
    TenantService tenants;

    @Autowired
    WarehouseService warehouses;

    @Autowired
    StockService stock;

    private ShopScenario shop;

    @BeforeEach
    void createShop() throws Exception {
        clock.advance(Duration.ofHours(1));
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 10, List.of());
    }

    @Test
    void aPaidOrderIsCancelledAndRefundedWithinAnHour() throws Exception {
        JsonNode order = shop.paidOrder("anna@example.com", 2, "");
        clock.advance(Duration.ofMinutes(59));
        shop.customer(get(url(order)), "")
                .andExpect(jsonPath("$.cancellableUntil").isNotEmpty());

        cancel(order)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.refundedTotal").value(45.90))
                .andExpect(jsonPath("$.cancellableUntil").isEmpty());
        shop.staff(get(ADMIN + "/orders/" + order.get("id").asString() + "/management"), "")
                .andExpect(jsonPath("$.history[*].description").value(hasItem("Annullo chiesto dal cliente")));
        cancel(order).andExpect(status().isUnprocessableContent());
        // La merce e' tornata: si possono comprare di nuovo tutti i 10 pezzi.
        assertThat(shop.checkout(10)).isNotBlank();
    }

    @Test
    void anHourLaterOnlyTheCompanyCanCancel() throws Exception {
        JsonNode order = shop.paidOrder("anna@example.com", 1, "");
        clock.advance(Duration.ofMinutes(60));
        shop.customer(get(url(order)), "")
                .andExpect(jsonPath("$.cancellableUntil").isEmpty());
        cancel(order)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_CANCEL_NOT_ALLOWED"));
        shop.staff(post(ADMIN + "/orders/" + order.get("id").asString() + "/cancel"), "")
                .andExpect(status().isOk());
    }

    @Test
    void aShippedOrderIsReturnedNotCancelled() throws Exception {
        String session = shop.read(
                        shop.customer(post(ACCOUNT + "/register"), """
                        {"email":"anna@example.com","firstName":"Anna","lastName":"Rossi","password":"password-lunga"}
                        """).andExpect(status().isCreated()))
                .get("token")
                .asString();
        JsonNode order = shop.order("anna@example.com", 1, "PAYMENT_CASH_ON_DELIVERY", "", session);
        mine(session)
                .andExpect(jsonPath("$[0].cancellableUntil").isNotEmpty())
                .andExpect(jsonPath("$[0].returnable").value(false));

        String admin = ADMIN + "/orders/" + order.get("id").asString();
        shop.staff(post(admin + "/shipments"), "{}").andExpect(status().isOk());
        cancel(order).andExpect(status().isUnprocessableContent());
        shop.staff(post(admin + "/steps"), "{\"step\":\"DELIVERED\",\"paymentReceived\":true}")
                .andExpect(status().isOk());
        mine(session)
                .andExpect(jsonPath("$[0].cancellableUntil").isEmpty())
                .andExpect(jsonPath("$[0].returnable").value(true))
                .andExpect(jsonPath("$[0].returnUntil").isNotEmpty())
                .andExpect(jsonPath("$[0].url").value(org.hamcrest.Matchers.startsWith("https://" + shop.domain)));
        clock.advance(Duration.ofDays(14));
        mine(session).andExpect(jsonPath("$[0].returnable").value(false));
    }

    @Test
    void theCompanyChoosesHowLong() throws Exception {
        settings(0).andExpect(status().isOk());
        JsonNode order = shop.paidOrder("anna@example.com", 1, "");
        cancel(order).andExpect(status().isUnprocessableContent());
        settings(120).andExpect(jsonPath("$.customerCancelMinutes").value(120));
        clock.advance(Duration.ofMinutes(90));
        cancel(order).andExpect(status().isOk());
    }

    @Test
    void anotherShopCannotCancelIt() throws Exception {
        JsonNode order = shop.paidOrder("anna@example.com", 1, "");
        ShopScenario other = ShopScenario.create(mvc, json, tenants);
        other.customer(post(url(order) + "/cancel"), "").andExpect(status().isNotFound());
    }

    private ResultActions settings(int minutes) throws Exception {
        return shop.staff(put(ADMIN + "/order-settings"), """
                {"returnsEnabled":true,"returnDays":14,"refundShipping":true,"accountsEnabled":true,
                 "notifyEmail":true,"notifySms":false,"notifyWhatsapp":false,"customerCancelMinutes":%d}
                """.formatted(minutes));
    }

    private ResultActions mine(String session) throws Exception {
        return shop.customer(get(ACCOUNT + "/orders").header("X-Shop-Account", session), "");
    }

    private ResultActions cancel(JsonNode order) throws Exception {
        return shop.customer(post(url(order) + "/cancel"), "");
    }

    private static String url(JsonNode order) {
        return SHOP + "/orders/" + order.get("token").asString();
    }
}
