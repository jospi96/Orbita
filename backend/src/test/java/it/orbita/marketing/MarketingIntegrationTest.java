package it.orbita.marketing;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
import it.orbita.marketing.service.CampaignService;
import it.orbita.marketing.service.CartReminderService;
import it.orbita.notification.dao.NotificationRepository;
import it.orbita.notification.entity.Notification;
import it.orbita.notification.service.NotificationService;
import it.orbita.support.MovableClock;
import it.orbita.support.ShopScenario;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.UpdateModulesRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.service.TenantService;

import static it.orbita.support.ShopScenario.ADMIN;
import static it.orbita.support.ShopScenario.SHOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Newsletter con doppia conferma, invio a blocchi e promemoria dei carrelli abbandonati. */
@SpringBootTest(properties = "orbita.marketing.batch-size=2")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(MovableClock.Config.class)
class MarketingIntegrationTest {

    private static final String MARKETING = "/api/v1/marketing";
    private static final String NEWSLETTER = SHOP + "/newsletter";
    private static final Pattern TOKEN = Pattern.compile("/(?:confirm|preferences)/([\\w-]+)");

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
    CampaignService campaigns;

    @Autowired
    CartReminderService reminders;

    @Autowired
    NotificationService notifications;

    @Autowired
    NotificationRepository messages;

    private ShopScenario shop;

    @BeforeEach
    void createShop() throws Exception {
        clock.advance(Duration.ofHours(2)); // riparte da zero anche il limite alle iscrizioni
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 50, List.of());
    }

    // --- newsletter ----------------------------------------------------------------------------

    @Test
    void theSubscriptionCountsOnlyAfterTheConfirmation() throws Exception {
        shop.customer(get(NEWSLETTER), "")
                .andExpect(jsonPath("$.newsletter").value(true))
                .andExpect(jsonPath("$.cartReminders").value(false));
        shop.customer(post(NEWSLETTER), "{\"email\":\"anna@example.com\",\"consent\":false}")
                .andExpect(status().isBadRequest());
        subscribe("Anna@example.com", "Anna");
        Notification confirmation = mailsTo("anna@example.com").getFirst();
        assertThat(confirmation.getHtml()).contains("https://" + shop.domain + "/shop/newsletter/confirm/");
        contacts("PENDING").andExpect(jsonPath("$.subscribed").value(0));

        String contact = NEWSLETTER + "/contacts/" + token(confirmation);
        shop.customer(post(contact + "/confirm"), "")
                .andExpect(jsonPath("$.newsletter").value("SUBSCRIBED"))
                .andExpect(jsonPath("$.email").value("an***@example.com"));
        contacts("SUBSCRIBED").andExpect(jsonPath("$.items[0].source").value("FOOTER"));

        // Chi e' gia' iscritto non riceve un'altra conferma, e la risposta non lo dice.
        subscribe("anna@example.com", null);
        assertThat(mailsTo("anna@example.com")).hasSize(1);
        assertThat(shop.staff(get(MARKETING + "/contacts/export"), "")
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .contains("anna@example.com;Anna;it");

        shop.customer(post(contact + "/unsubscribe"), "").andExpect(status().isNoContent());
        shop.customer(get(contact), "")
                .andExpect(jsonPath("$.newsletter").value("UNSUBSCRIBED"))
                .andExpect(jsonPath("$.cartReminders").value(false));
        // Un vecchio link di conferma non riattiva niente: ci vuole una scelta nella pagina.
        shop.customer(post(contact + "/confirm"), "")
                .andExpect(jsonPath("$.newsletter").value("UNSUBSCRIBED"));
        shop.customer(put(contact), "{\"newsletter\":true,\"cartReminders\":true}")
                .andExpect(jsonPath("$.newsletter").value("SUBSCRIBED"));
        shop.customer(get(NEWSLETTER + "/contacts/inventato"), "").andExpect(status().isNotFound());
    }

    @Test
    void theFormCannotFloodAMailbox() throws Exception {
        for (int i = 0; i < 3; i++) {
            subscribe("anna@example.com", null);
        }
        shop.customer(post(NEWSLETTER), "{\"email\":\"anna@example.com\",\"consent\":true}")
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void theNewsletterLeavesInBatchesToTheSubscribersOnly() throws Exception {
        for (String name : List.of("anna", "bruno", "carla")) {
            subscribe(name + "@example.com", name);
            shop.customer(
                            post(NEWSLETTER + "/contacts/"
                                    + token(mailsTo(name + "@example.com").getFirst()) + "/confirm"),
                            "")
                    .andExpect(status().isOk());
        }
        subscribe("inattesa@example.com", null);
        notifications.dispatchDue();

        String campaign = MARKETING + "/campaigns/" + shop.id(shop.staff(post(MARKETING + "/campaigns"), campaign()));
        shop.staff(post(MARKETING + "/campaigns/preview"), campaign())
                .andExpect(jsonPath("$.subject").value("Novità per Anna"))
                .andExpect(jsonPath("$.html").value(org.hamcrest.Matchers.containsString("&lt;script&gt;")));
        shop.staff(post(campaign + "/test"), "{\"email\":\"prova@example.com\"}")
                .andExpect(status().isNoContent());
        assertThat(mailsTo("prova@example.com").getFirst().getSubject()).isEqualTo("[Prova] Novità per Anna");
        shop.staff(post(campaign + "/schedule"), "{\"at\":\"2020-01-01T10:00:00Z\"}")
                .andExpect(status().isUnprocessableContent());

        shop.staff(get(MARKETING + "/storefronts"), "")
                .andExpect(jsonPath("$[0].id").value(shop.storefront.toString()));
        shop.staff(get(MARKETING + "/products?q=magli&storefrontId=" + shop.storefront), "")
                .andExpect(jsonPath("$[0].id").value(shop.product.toString()));
        shop.staff(get(MARKETING + "/products?ids=" + shop.product + "&storefrontId=" + shop.storefront), "")
                .andExpect(jsonPath("$", hasSize(1)));

        Instant tomorrow = clock.instant().plus(Duration.ofDays(1));
        shop.staff(post(campaign + "/schedule"), "{\"at\":\"" + tomorrow + "\"}")
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.audience").value(3));
        shop.staff(put(campaign), campaign()).andExpect(status().isConflict());
        campaigns.sendDue();
        shop.staff(get(campaign), "").andExpect(jsonPath("$.recipients").value(0));

        clock.advance(Duration.ofDays(1));
        campaigns.sendDue();
        shop.staff(get(campaign), "")
                .andExpect(jsonPath("$.status").value("SENDING"))
                .andExpect(jsonPath("$.recipients").value(2));
        campaigns.sendDue();
        campaigns.sendDue();
        notifications.dispatchDue();
        shop.staff(get(campaign), "")
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.recipients").value(3))
                .andExpect(jsonPath("$.delivered").value(3))
                .andExpect(jsonPath("$.failed").value(0));
        List<Notification> bruno = mailsTo("bruno@example.com");
        assertThat(bruno).hasSize(2);
        assertThat(bruno.getLast().getSubject()).isEqualTo("Novità per bruno");
        // Dopo l'invio il contenuto non resta nel database.
        assertThat(bruno.getLast().getHtml()).isNull();
        assertThat(bruno.getLast().getUnsubscribeUrl()).startsWith("https://" + shop.domain + "/api/v1/shop/");
        assertThat(mailsTo("inattesa@example.com")).hasSize(1);
        shop.staff(delete(campaign), "").andExpect(status().isNoContent());
    }

    @Test
    void aScheduledNewsletterGoesBackToDraftAndNeedsSubscribers() throws Exception {
        String campaign = MARKETING + "/campaigns/" + shop.id(shop.staff(post(MARKETING + "/campaigns"), campaign()));
        shop.staff(post(campaign + "/schedule"), "{}").andExpect(status().isUnprocessableContent());
        JsonNode contact = shop.read(shop.staff(post(MARKETING + "/contacts"), """
                {"storefrontId":"%s","email":"dora@example.com","firstName":"Dora"}
                """.formatted(shop.storefront))
                .andExpect(status().isCreated()));
        shop.customer(
                post(NEWSLETTER + "/contacts/"
                        + token(mailsTo("dora@example.com").getFirst()) + "/confirm"),
                "");
        shop.staff(post(campaign + "/schedule"), "{}")
                .andExpect(jsonPath("$.status").value("SCHEDULED"));
        shop.staff(delete(campaign), "").andExpect(status().isConflict());
        shop.staff(post(campaign + "/cancel"), "")
                .andExpect(jsonPath("$.status").value("DRAFT"));
        String id = contact.get("id").asString();
        shop.staff(post(MARKETING + "/contacts/" + id + "/unsubscribe"), "")
                .andExpect(jsonPath("$.newsletter").value("UNSUBSCRIBED"));
        shop.staff(delete(MARKETING + "/contacts/" + id), "").andExpect(status().isNoContent());
        shop.staff(get(MARKETING + "/contacts?q=dora"), "")
                .andExpect(jsonPath("$.total").value(0));
    }

    // --- carrelli ------------------------------------------------------------------------------

    @Test
    void anAbandonedCartIsRememberedTwiceAndTheOrderCountsAsRecovered() throws Exception {
        shop.staff(post(ADMIN + "/discount-codes"), """
                {"code":"TORNA10","type":"PERCENT","amount":10,"active":true,"uses":0}
                """).andExpect(status().isCreated());
        settings("true", 4, "24", "\"TORNA10\"").andExpect(status().isOk());
        String cart = shop.cart(2);
        String silent = shop.cart(1); // senza consenso: nessuna email
        shop.customer(
                        put(SHOP + "/carts/" + cart + "/contact"),
                        "{\"allowed\":true,\"email\":\"Anna@example.com\",\"firstName\":\"Anna\"}")
                .andExpect(status().isNoContent());

        reminders.sendDue();
        assertThat(mailsTo("anna@example.com")).isEmpty();
        clock.advance(Duration.ofHours(4));
        reminders.sendDue();
        reminders.sendDue();
        assertThat(mailsTo("anna@example.com")).hasSize(1);
        assertThat(mailsTo("anna@example.com").getFirst().getHtml())
                .contains("/shop/cart/recover/" + cart, "Maglietta", "2 x 20,00 EUR")
                .doesNotContain("TORNA10");
        clock.advance(Duration.ofHours(20));
        reminders.sendDue();
        reminders.sendDue();
        assertThat(mailsTo("anna@example.com")).hasSize(2);
        assertThat(mailsTo("anna@example.com").getLast().getHtml()).contains("?code=TORNA10");
        assertThat(messages.findAll().stream().filter(this::mine))
                .noneMatch(m -> m.getHtml() != null && m.getHtml().contains(silent));

        shop.customer(post(SHOP + "/carts/" + cart + "/checkout"), "").andExpect(status().isOk());
        JsonNode order =
                shop.read(shop.customer(post(SHOP + "/carts/" + cart + "/orders"), """
                {"email":"anna@example.com","firstName":"Anna","lastName":"Rossi","deliveryMethod":"PICKUP",
                 "pickupPointId":"%s","paymentMethod":"PAYMENT_BANK_TRANSFER","termsAccepted":true}
                """.formatted(shop.pickupPoint))
                        .andExpect(status().isCreated()));
        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> shop.staff(get(MARKETING + "/cart-reminders"), "")
                        .andExpect(jsonPath("$.total").value(2))
                        .andExpect(jsonPath("$.lastMonth.carts").value(1))
                        .andExpect(jsonPath("$.lastMonth.orders").value(1))
                        .andExpect(jsonPath("$.lastMonth.revenue").value(40.0))
                        .andExpect(jsonPath("$.items[0].orderNumber")
                                .value(order.get("number").asString())));
        shop.staff(post(ADMIN + "/orders/" + order.get("id").asString() + "/cancel"), "")
                .andExpect(status().isOk());
        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> shop.staff(get(MARKETING + "/cart-reminders"), "")
                        .andExpect(jsonPath("$.lastMonth.orders").value(0)));
    }

    @Test
    void whoStopsTheRemindersOrIsLateDoesNotReceiveThem() throws Exception {
        settings("true", 4, "null", "null").andExpect(status().isOk());
        String cart = shop.cart(1);
        contact(cart, "anna@example.com");
        clock.advance(Duration.ofHours(5));
        reminders.sendDue();
        String token = token(mailsTo("anna@example.com").getFirst());
        shop.customer(put(NEWSLETTER + "/contacts/" + token), "{\"newsletter\":false,\"cartReminders\":false}")
                .andExpect(jsonPath("$.cartReminders").value(false));
        clock.advance(Duration.ofDays(10));
        contact(shop.cart(1), "anna@example.com");
        contact(shop.cart(1), "tardi@example.com");
        clock.advance(Duration.ofHours(5));
        tenants.updateModules(shop.tenant, new UpdateModulesRequest(Set.of(ModuleCode.ECOMMERCE)));
        reminders.sendDue();
        assertThat(mailsTo("tardi@example.com")).isEmpty();
        shop.customer(get(NEWSLETTER), "").andExpect(jsonPath("$.newsletter").value(false));
        tenants.updateModules(
                shop.tenant, new UpdateModulesRequest(Set.of(ModuleCode.ECOMMERCE, ModuleCode.MARKETING)));
        clock.advance(Duration.ofDays(5));
        reminders.sendDue();
        assertThat(mailsTo("anna@example.com")).hasSize(1);
        assertThat(mailsTo("tardi@example.com")).isEmpty();
    }

    @Test
    void theSettingsAreChecked() throws Exception {
        settings("true", 24, "4", "null").andExpect(status().isUnprocessableContent());
        settings("true", 4, "24", "\"INVENTATO\"").andExpect(status().isUnprocessableContent());
        mvc.perform(get(MARKETING + "/settings").with(TestTokens.staffOf(shop.tenant, "STOREFRONT_MANAGE")))
                .andExpect(status().isForbidden());
    }

    // --- supporto ------------------------------------------------------------------------------

    private String campaign() {
        return """
                {"storefrontId":"%s","subject":"Novità per {nome}",
                 "body":"Ciao {nome},\\n\\nguarda <script> https://example.com/a?b=1&c=2.","productIds":["%s"]}
                """.formatted(shop.storefront, shop.product);
    }

    private ResultActions settings(String recovery, int first, String second, String code) throws Exception {
        return shop.staff(put(MARKETING + "/settings"), """
                {"newsletterEnabled":true,"cartRecoveryEnabled":%s,"firstReminderHours":%d,
                 "secondReminderHours":%s,"secondReminderCode":%s}
                """.formatted(recovery, first, second, code));
    }

    private void contact(String cart, String email) throws Exception {
        shop.customer(put(SHOP + "/carts/" + cart + "/contact"), "{\"allowed\":true,\"email\":\"" + email + "\"}")
                .andExpect(status().isNoContent());
    }

    private void subscribe(String email, String name) throws Exception {
        String firstName = name == null ? "null" : "\"" + name + "\"";
        shop.customer(
                        post(NEWSLETTER),
                        "{\"email\":\"%s\",\"firstName\":%s,\"consent\":true}".formatted(email, firstName))
                .andExpect(status().isAccepted());
    }

    private ResultActions contacts(String status) throws Exception {
        return shop.staff(get(MARKETING + "/contacts?newsletter=" + status), "")
                .andExpect(jsonPath("$.items", hasSize(1)));
    }

    private boolean mine(Notification message) {
        return message.getTenantId().equals(shop.tenant);
    }

    /** Email HTML dell'azienda a un indirizzo, dalla prima. */
    private List<Notification> mailsTo(String email) {
        return messages.findAll().stream()
                .filter(this::mine)
                .filter(message -> email.equals(message.getRecipient().email()))
                .filter(message -> message.getHtml() != null || message.getBody() == null)
                .sorted(Comparator.comparing(Notification::getScheduledAt))
                .toList();
    }

    private static String token(Notification message) {
        Matcher matcher = TOKEN.matcher(message.getHtml());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }
}
