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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.ecommerce.event.ShopMessageRequested;
import it.orbita.ecommerce.service.ReviewService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.support.MovableClock;
import it.orbita.support.ShopScenario;
import it.orbita.tenant.service.TenantService;

import static it.orbita.support.ShopScenario.ADMIN;
import static it.orbita.support.ShopScenario.SHOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Recensioni: le scrive chi ha comprato, l'azienda le approva, il negozio le mostra. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
@Import(MovableClock.Config.class)
class ReviewIntegrationTest {

    private static final String REVIEWS = ADMIN + "/reviews";
    private static final String FIVE_STARS = """
            {"productCode":"TSHIRT","rating":5,"title":"Perfetta","body":"Cotone morbido."}
            """;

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

    @Autowired
    ReviewService reviews;

    @Autowired
    ApplicationEvents events;

    private ShopScenario shop;

    @BeforeEach
    void createShop() throws Exception {
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 20, List.of());
    }

    @Test
    void aBuyerReviewsTheShippedProductAndTheCompanyApprovesIt() throws Exception {
        JsonNode order = shop.paidOrder("anna@example.com", 1, "");
        String page = SHOP + "/orders/" + order.get("token").asString() + "/reviews";
        shop.customer(get(page), "").andExpect(jsonPath("$.open").value(false));
        shop.customer(post(page), FIVE_STARS)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_REVIEW_NOT_ALLOWED"));

        ship(order);
        shop.customer(get(page), "")
                .andExpect(jsonPath("$.open").value(true))
                .andExpect(jsonPath("$.author").value("Anna R."))
                .andExpect(jsonPath("$.items", hasSize(1)));
        shop.customer(post(page), FIVE_STARS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].status").value("PENDING"));
        shop.customer(post(page), FIVE_STARS).andExpect(status().isUnprocessableContent());

        // Prima dell'approvazione il negozio non la mostra.
        shop.customer(get(SHOP + "/products/TSHIRT"), "")
                .andExpect(jsonPath("$.reviewCount").value(0));
        JsonNode pending = shop.read(shop.staff(get(REVIEWS + "?status=PENDING"), "")
                .andExpect(jsonPath("$.pending").value(1)));
        String id = pending.get("items").get(0).get("id").asString();
        shop.staff(put(REVIEWS + "/" + id), """
                {"status":"PUBLISHED","reply":"Grazie Anna!","showOnHome":true}
                """)
                .andExpect(jsonPath("$.showOnHome").value(true));

        shop.customer(get(SHOP + "/products/TSHIRT"), "")
                .andExpect(jsonPath("$.rating").value(5.0))
                .andExpect(jsonPath("$.reviewCount").value(1));
        shop.customer(get(SHOP + "/products/TSHIRT/reviews"), "")
                .andExpect(jsonPath("$.items[0].author").value("Anna R."))
                .andExpect(jsonPath("$.items[0].reply").value("Grazie Anna!"))
                .andExpect(jsonPath("$.items[0].email").doesNotExist());
        shop.customer(get(SHOP + "/storefront"), "")
                .andExpect(jsonPath("$.testimonials[0].role").value("Maglietta"));

        shop.staff(put(REVIEWS + "/" + id), "{\"status\":\"REJECTED\",\"showOnHome\":true}")
                .andExpect(jsonPath("$.showOnHome").value(false));
        shop.customer(get(SHOP + "/storefront"), "").andExpect(jsonPath("$.testimonials", hasSize(0)));
        shop.staff(delete(REVIEWS + "/" + id), "").andExpect(status().isNoContent());
        shop.staff(get(REVIEWS), "").andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void theCompanyDecidesModerationAndCanTurnReviewsOff() throws Exception {
        settings(true, false, "null");
        JsonNode order = shop.paidOrder("anna@example.com", 1, "");
        ship(order);
        String page = SHOP + "/orders/" + order.get("token").asString() + "/reviews";
        shop.customer(post(page), "{\"productCode\":\"ALTRO\",\"rating\":4}")
                .andExpect(status().isUnprocessableContent());
        shop.customer(post(page), "{\"productCode\":\"TSHIRT\",\"rating\":9}").andExpect(status().isBadRequest());
        shop.customer(post(page), "{\"productCode\":\"TSHIRT\",\"rating\":4,\"author\":\"Annina\"}")
                .andExpect(jsonPath("$.items[0].status").value("PUBLISHED"));
        shop.customer(get(SHOP + "/products?q=maglietta"), "")
                .andExpect(jsonPath("$.items[0].rating").value(4.0));

        settings(false, false, "null");
        shop.customer(get(SHOP + "/products/TSHIRT/reviews"), "")
                .andExpect(jsonPath("$.total").value(0));
        shop.customer(get(SHOP + "/products/TSHIRT"), "")
                .andExpect(jsonPath("$.rating").doesNotExist());
        shop.customer(get(page), "").andExpect(jsonPath("$.open").value(false));
    }

    @Test
    void theInvitationLeavesOnceAfterTheChosenDays() throws Exception {
        settings(true, true, "7");
        ship(shop.paidOrder("anna@example.com", 1, ""));
        reviews.requestDue();
        assertThat(invitations()).isZero();
        clock.advance(Duration.ofDays(7).plusMinutes(1));
        reviews.requestDue();
        reviews.requestDue();
        assertThat(invitations()).isEqualTo(1);
    }

    private long invitations() {
        return events.stream(ShopMessageRequested.class)
                .filter(event -> event.tenantId().equals(shop.tenant))
                .filter(event -> event.subject().startsWith("Come è andata"))
                .count();
    }

    private void settings(boolean enabled, boolean moderated, String days) throws Exception {
        shop.staff(
                        put(REVIEWS + "/settings"),
                        "{\"enabled\":%s,\"moderated\":%s,\"requestDays\":%s}".formatted(enabled, moderated, days))
                .andExpect(status().isOk());
    }

    private void ship(JsonNode order) throws Exception {
        shop.staff(post(ADMIN + "/orders/" + order.get("id").asString() + "/shipments"), "{\"carrier\":\"BRT\"}")
                .andExpect(status().isOk());
    }
}
