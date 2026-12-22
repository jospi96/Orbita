package it.orbita.report;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.notification.dao.NotificationRepository;
import it.orbita.notification.entity.Notification;
import it.orbita.notification.model.NotificationStatus;
import it.orbita.notification.service.NotificationService;
import it.orbita.report.service.ReportScheduleService;
import it.orbita.support.MovableClock;
import it.orbita.support.ShopScenario;
import it.orbita.support.TestTokens;
import it.orbita.tenant.service.TenantService;

import static it.orbita.support.ShopScenario.ADMIN;
import static it.orbita.support.ShopScenario.SHOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Report calcolati su ordini veri: maglietta a 20 euro (IVA 22%, costo 8), spedizione 5,90. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(MovableClock.Config.class)
class ReportIntegrationTest {

    private static final String REPORTS = "/api/v1/reports";
    private static final ZoneId ROME = ZoneId.of("Europe/Rome");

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
    ReportScheduleService schedules;

    @Autowired
    NotificationService notifications;

    @Autowired
    NotificationRepository messages;

    private ShopScenario shop;

    @BeforeEach
    void createShop() throws Exception {
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 30, List.of());
    }

    @Test
    void refundsAndReturnsReduceSalesAndMargins() throws Exception {
        String category = shop.id(shop.staff(post(ShopScenario.CATALOG + "/categories"), """
                {"name":"Abbigliamento","sortOrder":1}"""))
                .toString();
        shop.staff(put(ShopScenario.CATALOG + "/products/" + shop.product), """
                {"code":"TSHIRT","type":"PHYSICAL","vatRate":22,"price":20,"categoryIds":["%s"],
                 "translations":[{"language":"it","title":"Maglietta"}]}
                """.formatted(category))
                .andExpect(status().isOk());
        // Rimborso libero del 20%: pesa su articoli e spedizione.
        JsonNode first = shop.paidOrder("anna@example.com", 2, "");
        shop.staff(post(ADMIN + "/orders/" + first.get("id").asString() + "/refunds"), "{\"amount\":9.18}")
                .andExpect(status().isOk());
        // Resi due pezzi su tre: uno torna in magazzino, l'altro e' rovinato e resta un costo.
        returnTwoOf(shop.paidOrder("luca@example.com", 3, ""));
        // Non pagato e annullato: non sono vendite.
        shop.order("rita@example.com", 1, "PAYMENT_BANK_TRANSFER");

        JsonNode products = table("SALES_BY_PRODUCT", "");
        assertThat(cells(products.get("rows").get(0)))
                .containsExactly("TSHIRT", "Maglietta", "2", "3", "52.00", "42.62", "100.0");

        JsonNode margins = table("MARGIN_BY_ORDER", "");
        // 32 euro senza IVA meno due pezzi da 8; 20 euro senza IVA meno i due pezzi non rientrati.
        assertThat(cells(margins.get("rows").get(0)).subList(3, 7)).containsExactly("26.23", "16.00", "10.23", "39.0");
        assertThat(cells(margins.get("rows").get(1)).subList(3, 7)).containsExactly("16.39", "16.00", "0.39", "2.4");

        JsonNode countries = table("SALES_BY_COUNTRY", "");
        // 36,72 del primo ordine e 25,90 del secondo, con la spedizione.
        assertThat(cells(countries.get("rows").get(0)).subList(0, 4)).containsExactly("Italia", "2", "3", "62.62");
        assertThat(cells(table("SALES_BY_CHANNEL", "").get("rows").get(0))).contains("Negozio online", "62.62");
        assertThat(cells(table("SALES_BY_CATEGORY", "").get("rows").get(0))).contains("Abbigliamento", "52.00");
        assertThat(cells(table("SALES_BY_BRAND", "").get("rows").get(0))).contains("Senza marchio", "52.00");

        JsonNode days = table("SALES_BY_PERIOD", "");
        assertThat(days.get("rows").size()).isEqualTo(30);
        assertThat(cells(days.get("rows").get(29))).contains("62.62", "49.18");
        assertThat(table("SALES_BY_PERIOD", "&granularity=MONTH").get("rows").size())
                .isBetween(1, 2);

        shop.staff(get(REPORTS + "/dashboard"), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.current.sales").value(62.62))
                .andExpect(jsonPath("$.current.orders").value(2))
                .andExpect(jsonPath("$.current.averageOrder").value(31.31))
                .andExpect(jsonPath("$.current.margin").value(10.62))
                .andExpect(jsonPath("$.previous.orders").value(0))
                .andExpect(jsonPath("$.series.length()").value(30))
                .andExpect(jsonPath("$.products[0].label").value("Maglietta"))
                .andExpect(jsonPath("$.stock.value").value(208.0));
    }

    @Test
    void theMarginKeepsTheCostOfTheDayOfTheSale() throws Exception {
        shop.paidOrder("anna@example.com", 1, "");
        shop.staff(post("/api/v1/inventory/movements"), """
                {"type":"RECEIPT","warehouseId":"%s","variantId":"%s","quantity":29,"unitCost":12}
                """.formatted(shop.warehouse, shop.tshirt))
                .andExpect(status().isCreated());

        JsonNode margins = table("MARGIN_BY_PRODUCT", "");
        assertThat(cells(margins.get("rows").get(0)).subList(3, 7)).containsExactly("16.39", "8.00", "8.39", "51.2");
        // Ora il costo medio e' 10: 58 pezzi valgono 580 euro.
        assertThat(cells(table("STOCK_VALUE", "").get("totals"))).containsExactly("Totale", "", "58", null, "580.00");
    }

    @Test
    void stockReportsFindStaleAndLowProducts() throws Exception {
        shop.staff(put("/api/v1/inventory/items/" + shop.tshirt), "{\"reorderThreshold\":30}")
                .andExpect(status().isOk());
        assertThat(cells(table("LOW_STOCK", "").get("rows").get(0)))
                .containsExactly("TSHIRT", "Maglietta", "30", "30", "30");

        assertThat(table("STALE_PRODUCTS", "&days=3650").get("rows").size()).isZero();
        clock.advance(Duration.ofDays(100));
        assertThat(cells(table("STALE_PRODUCTS", "").get("rows").get(0))).contains("TSHIRT", "30", "240.00");
        assertThat(table("EXPIRING_LOTS", "").get("rows").size()).isZero();
    }

    @Test
    void reportsAreExportedAsCsvAndExcel() throws Exception {
        shop.paidOrder("anna@example.com", 1, "");
        LocalDate today = LocalDate.ofInstant(clock.instant(), ROME);
        String url = REPORTS + "/tables/SALES_BY_PRODUCT/export?from=" + today + "&to=" + today;

        var csv = shop.staff(get(url + "&format=CSV"), "")
                .andExpect(status().isOk())
                .andExpect(header().string(
                                HttpHeaders.CONTENT_DISPOSITION,
                                containsString("vendite-per-prodotto-" + today + "-" + today + ".csv")))
                .andReturn()
                .getResponse();
        assertThat(csv.getContentAsString(StandardCharsets.UTF_8))
                .contains(
                        "Codice;Prodotto;Ordini", "TSHIRT;Maglietta;1;1;20,00;16,39;100,0", "Totale;;1;1;20,00;16,39;");

        byte[] excel = shop.staff(get(url + "&format=XLSX"), "")
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        Map<String, String> parts = unzip(excel);
        assertThat(parts.get("xl/worksheets/sheet1.xml")).contains("<v>16.39</v>");
        assertThat(parts.get("xl/sharedStrings.xml")).contains("Vendite per prodotto", "Maglietta");

        shop.staff(get(REPORTS + "/tables/SALES_BY_PERIOD?from=2027-02-01&to=2027-01-01"), "")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("REPORT_INVALID_PERIOD"));
        mvc.perform(get(REPORTS + "/dashboard").with(TestTokens.staffOf(shop.tenant, "PRODUCTS_MANAGE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void scheduledReportsAreMailedOncePerPeriod() throws Exception {
        String body = """
                {"type":"SALES_BY_PERIOD","format":"XLSX","frequency":"DAILY",
                 "recipients":["titolare@example.com","commercialista@example.com"],"enabled":%s}
                """;
        JsonNode schedule = shop.read(shop.staff(post(REPORTS + "/schedules"), body.formatted(true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Vendite per periodo")));
        String url = REPORTS + "/schedules/" + schedule.get("id").asString();
        schedules.sendDue();
        assertThat(mails(schedule)).isEmpty();

        clock.advance(Duration.ofDays(1));
        schedules.sendDue();
        schedules.sendDue();
        assertThat(mails(schedule)).hasSize(2).allSatisfy(mail -> {
            assertThat(mail.getSubject()).startsWith("Vendite per periodo - Negozio");
            assertThat(mail.getAttachment()).isNotNull();
            assertThat(mail.getAttachment().getName())
                    .startsWith("vendite-per-periodo-")
                    .endsWith(".xlsx");
        });
        while (notifications.dispatchDue() > 0) {
            // Gli altri test possono aver lasciato altri messaggi in coda.
        }
        assertThat(mails(schedule)).hasSize(2).allSatisfy(mail -> {
            assertThat(mail.getStatus()).isEqualTo(NotificationStatus.SENT);
            assertThat(mail.getAttachment()).isNull();
        });

        shop.staff(put(url), body.formatted(false))
                .andExpect(jsonPath("$.enabled").value(false));
        clock.advance(Duration.ofDays(2));
        schedules.sendDue();
        assertThat(mails(schedule)).hasSize(2);
        shop.staff(post(url + "/run"), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastRunAt").isNotEmpty());
        assertThat(mails(schedule)).hasSize(4);
        shop.staff(delete(url), "").andExpect(status().isNoContent());
        shop.staff(post(REPORTS + "/schedules"), """
                {"type":"STOCK_VALUE","format":"CSV","frequency":"MONTHLY","recipients":["non-una-email"],"enabled":true}
                """).andExpect(status().isBadRequest());
    }

    @Test
    void theActivityLogShowsWhoDidWhat() throws Exception {
        JsonNode order = shop.paidOrder("anna@example.com", 1, "");

        mvc.perform(get("/api/v1/activity").with(TestTokens.staffOf(shop.tenant, "USERS_MANAGE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].summary")
                        .value(hasItems(
                                "Ordine " + order.get("number").asString() + " segnato come pagato",
                                "Prodotto TSHIRT pubblicato online",
                                "Carico di TSHIRT in Centrale: +30")));
        shop.staff(get("/api/v1/activity"), "").andExpect(status().isForbidden());
    }

    private void returnTwoOf(JsonNode order) throws Exception {
        String url = ADMIN + "/orders/" + order.get("id").asString();
        shop.staff(put(ADMIN + "/order-settings"), """
                {"returnsEnabled":true,"returnDays":30,"refundShipping":true,"accountsEnabled":true,
                 "notifyEmail":true,"notifySms":false,"notifyWhatsapp":false}
                """).andExpect(status().isOk());
        shop.staff(post(url + "/shipments"), "{}").andExpect(status().isOk());
        shop.staff(post(url + "/steps"), "{\"step\":\"DELIVERED\"}").andExpect(status().isOk());
        JsonNode options = shop.read(
                shop.customer(post(SHOP + "/orders/" + order.get("token").asString() + "/returns"), """
                        {"reason":"Taglia sbagliata","lines":[{"orderLine":0,"quantity":2}]}""")
                        .andExpect(status().isOk()));
        String item =
                ADMIN + "/returns/" + options.get("returns").get(0).get("id").asString();
        shop.staff(post(item + "/decision"), "{\"approved\":true}").andExpect(status().isOk());
        shop.staff(post(item + "/receipt"), "{\"restock\":{\"0\":1}}").andExpect(status().isOk());
        shop.staff(post(item + "/refund"), "{\"amount\":40}").andExpect(status().isOk());
    }

    private JsonNode table(String type, String parameters) throws Exception {
        return shop.read(shop.staff(get(REPORTS + "/tables/" + type + "?" + parameters), "")
                .andExpect(status().isOk()));
    }

    private static List<String> cells(JsonNode row) {
        return row.valueStream()
                .map(cell -> cell.isNull() ? null : cell.asString())
                .toList();
    }

    private List<Notification> mails(JsonNode schedule) {
        return messages.findAll().stream()
                .filter(m -> m.getReferenceId() != null
                        && schedule.get("id")
                                .asString()
                                .equals(m.getReferenceId().toString()))
                .toList();
    }

    private static Map<String, String> unzip(byte[] content) throws Exception {
        Path file = Files.createTempFile("report", ".xlsx");
        Files.write(file, content);
        Map<String, String> parts = new TreeMap<>();
        try (ZipFile zip = new ZipFile(file.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                parts.put(
                        entry.getName(), new String(zip.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8));
            }
        } finally {
            Files.delete(file);
        }
        return parts;
    }
}
