package it.orbita.billing;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.billing.model.SdiStatus;
import it.orbita.billing.service.SdiExchangeService;
import it.orbita.billing.spi.EInvoiceException;
import it.orbita.billing.spi.SdiOutcome;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.support.MovableClock;
import it.orbita.support.ShopScenario;
import it.orbita.support.TestTokens;
import it.orbita.tenant.service.TenantService;

import static it.orbita.support.ShopScenario.ADMIN;
import static it.orbita.support.ShopScenario.SHOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Dalla vendita al documento fiscale, attraverso le API e gli eventi veri. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({FakeSdiConfig.class, MovableClock.Config.class})
class BillingIntegrationTest {

    private static final String BILLING = "/api/v1/billing";
    private static final String TAX_CODE = "RSSNNA80A41L219X";
    private static final String PRIVATE_INVOICE = """
            ,"invoice":{"name":"Anna Rossi","taxCode":"%s"}""".formatted(TAX_CODE);
    private static final String PERIOD = "?from=2020-01-01&to=2020-12-31";

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TenantService tenants;

    @Autowired
    WarehouseService warehouses;

    @Autowired
    StockService stock;

    @Autowired
    SdiExchangeService exchange;

    @Autowired
    FakeSdiConfig.FakeSdi sdi;

    @Autowired
    MovableClock clock;

    private ShopScenario shop;

    @BeforeEach
    void createShop() throws Exception {
        sdi.failure = null;
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 30, List.of());
        settings("").andExpect(status().isOk());
    }

    @Test
    void aSaleWithoutInvoiceGoesToTheReceiptsAndTheRefundTakesItBack() throws Exception {
        JsonNode order = shop.paidOrder("anna@example.com", 2, "");
        eventually(() -> receipts().andExpect(jsonPath("$.total").value(45.90)));

        refund(order, "20");

        eventually(() -> receipts()
                .andExpect(jsonPath("$.total").value(25.90))
                .andExpect(jsonPath("$.days", hasSize(1)))
                .andExpect(jsonPath("$.days[0].operations").value(2))
                .andExpect(jsonPath("$.vat[0].rate").value(22.00))
                .andExpect(jsonPath("$.vat[0].vat").value(4.67)));
        documents().andExpect(jsonPath("$.total").value(0));
        String csv = text(BILLING + "/exports/receipts" + period());
        assertThat(csv).contains("Corrispettivo").contains("22,00;;no;25,90;21,23;4,67");
    }

    @Test
    void anInvoicedOrderGetsAnInvoiceAndACreditNote() throws Exception {
        JsonNode order = shop.paidOrder("anna@example.com", 2, PRIVATE_INVOICE);
        eventually(() -> documents().andExpect(jsonPath("$.total").value(1)));
        JsonNode invoice = document(0);
        int year =
                LocalDate.ofInstant(clock.instant(), ZoneId.of("Europe/Rome")).getYear();

        assertThat(invoice.get("number").asString()).isEqualTo("1/" + year);
        assertThat(invoice.get("taxable").decimalValue()).isEqualByComparingTo("37.62");
        assertThat(invoice.get("vat").decimalValue()).isEqualByComparingTo("8.28");
        assertThat(invoice.get("total").decimalValue()).isEqualByComparingTo("45.90");
        String xml = text(BILLING + "/documents/" + invoice.get("id").asString() + "/xml");
        assertThat(xml)
                .contains("<TipoDocumento>TD01</TipoDocumento>")
                .contains("<CodiceDestinatario>0000000</CodiceDestinatario>")
                .contains("<CodiceFiscale>" + TAX_CODE + "</CodiceFiscale>")
                .contains("<PrezzoUnitario>16.39344262</PrezzoUnitario>")
                .contains("<ImponibileImporto>37.62</ImponibileImporto><Imposta>8.28</Imposta>")
                .contains("<ImportoTotaleDocumento>45.90</ImportoTotaleDocumento>")
                .contains("<ModalitaPagamento>MP05</ModalitaPagamento>");

        clock.advance(Duration.ofMinutes(1));
        refund(order, "20");

        eventually(() -> documents().andExpect(jsonPath("$.total").value(2)));
        JsonNode credit = document(0);
        assertThat(credit.get("type").asString()).isEqualTo("CREDIT_NOTE");
        assertThat(credit.get("number").asString()).isEqualTo("NC1/" + year);
        assertThat(credit.get("relatedNumber").asString()).isEqualTo("1/" + year);
        assertThat(credit.get("total").decimalValue()).isEqualByComparingTo("20");
        assertThat(text(BILLING + "/documents/" + credit.get("id").asString() + "/xml"))
                .contains("<TipoDocumento>TD04</TipoDocumento>")
                .contains("<DatiFattureCollegate><IdDocumento>1/" + year + "</IdDocumento>");
        receipts().andExpect(jsonPath("$.days").isEmpty());

        String csv = text(BILLING + "/exports/documents" + period());
        assertThat(csv).contains("TD04;NC1/" + year).contains(";-16,39;-3,61;-20,00;READY");
        shop.staff(get(BILLING + "/exports/xml" + period()), "")
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/zip"));
    }

    @Test
    void aFreeLineOfAQuoteGoesInTheInvoiceWithItsDescriptionAndRate() throws Exception {
        String quotes = ShopScenario.ADMIN + "/quotes";
        JsonNode quote = shop.read(shop.staff(post(quotes), """
                {"storefrontId":"%s","language":"it","currency":"EUR","email":"anna@example.com",
                 "firstName":"Anna","lastName":"Rossi","validUntil":"%s","paymentMode":"PAY_NOW",
                 "lines":[{"title":"Tavolo su misura","quantity":1,"listPrice":110,"discountPercent":0,
                           "shipping":0,"vatRate":10,"physical":true,"toOrder":true}]}
                """.formatted(
                                shop.storefront,
                                LocalDate.ofInstant(clock.instant(), ZoneId.of("Europe/Rome"))
                                        .plusDays(5)))
                .andExpect(status().isCreated()));
        shop.staff(post(quotes + "/" + quote.get("id").asString() + "/send"), "")
                .andExpect(status().isOk());
        JsonNode order = shop.read(shop.customer(
                        post(ShopScenario.SHOP + "/quotes/" + quote.get("token").asString() + "/orders"),
                        """
                        {"revision":1,"order":{"email":"anna@example.com","firstName":"Anna","lastName":"Rossi",
                         "deliveryMethod":"SHIPPING","termsAccepted":true,"paymentMethod":"PAYMENT_BANK_TRANSFER",
                         "shippingAddress":{"line":"Via Po 1","postalCode":"10100","city":"Torino","province":"TO",
                                            "country":"IT"}%s}}
                        """.formatted(PRIVATE_INVOICE))
                .andExpect(status().isCreated()));
        shop.staff(post(ShopScenario.ADMIN + "/orders/" + order.get("id").asString() + "/payment"), "")
                .andExpect(status().isOk());

        eventually(() -> documents().andExpect(jsonPath("$.total").value(1)));
        String xml = text(BILLING + "/documents/" + document(0).get("id").asString() + "/xml");
        assertThat(xml)
                .contains("<Descrizione>Tavolo su misura</Descrizione>", "<AliquotaIVA>10.00</AliquotaIVA>")
                .doesNotContain("<CodiceArticolo>");
    }

    @Test
    void theCustomerDownloadsTheCourtesyCopyFromTheOrderPage() throws Exception {
        JsonNode order = shop.paidOrder("anna@example.com", 1, PRIVATE_INVOICE);
        String url = SHOP + "/orders/" + order.get("token").asString() + "/documents";
        eventually(() -> shop.customer(get(url), "").andExpect(jsonPath("$", hasSize(1))));
        String id = shop.read(shop.customer(get(url), "")).get(0).get("id").asString();

        byte[] pdf = shop.customer(get(url + "/" + id), "")
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(new PDFTextStripper().getText(document))
                    .contains("Moda S.r.l.")
                    .contains("Fattura n. 1/")
                    .contains("Anna Rossi")
                    .contains("25,90");
        }
        JsonNode other = shop.order("bruno@example.com", 1, "PAYMENT_BANK_TRANSFER");
        shop.customer(get(SHOP + "/orders/" + other.get("token").asString() + "/documents/" + id), "")
                .andExpect(status().isNotFound());
    }

    @Test
    void anInvoiceAskedLaterReversesTheReceiptAndTheRefunds() throws Exception {
        JsonNode order = shop.paidOrder("anna@example.com", 2, "");
        refund(order, "20");
        eventually(() -> receipts().andExpect(jsonPath("$.total").value(25.90)));
        String body = """
                {"orderNumber":"W-00001","recipient":{"name":"Rossi S.n.c.","vatId":"IT 01234567897","sdiCode":"abc1234",
                 "address":{"line":"Via Po 1","postalCode":"10100","city":"Torino","province":"TO","country":"IT"}}}
                """;

        shop.staff(post(BILLING + "/documents"), "{\"orderNumber\":\"W-00001\"}")
                .andExpect(status().isUnprocessableContent());
        shop.staff(post(BILLING + "/documents"), body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recipient.vatId").value("01234567897"))
                .andExpect(jsonPath("$.recipient.sdiCode").value("ABC1234"))
                .andExpect(jsonPath("$.total").value(45.90));

        receipts().andExpect(jsonPath("$.total").value(0));
        documents().andExpect(jsonPath("$.total").value(2));
        shop.staff(post(BILLING + "/documents"), body)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BILLING_ALREADY_INVOICED"));
    }

    @Test
    void aSaleAbroadCarriesTheVatOfTheDestination() throws Exception {
        shop.staff(put(ADMIN + "/vat-rules"), """
                        [{"country":"DE","consumerTreatment":"DESTINATION","standardRate":19,
                          "businessTreatment":"EXEMPT","businessNature":"N3.2"}]
                        """).andExpect(status().isOk());
        String token = shop.checkout(1);
        JsonNode order =
                shop.read(shop.customer(post(SHOP + "/carts/" + token + "/orders"), """
                {"email":"hans@example.com","firstName":"Hans","lastName":"M\u00fcller","deliveryMethod":"SHIPPING",
                 "shippingAddress":{"line":"Hauptstra\u00dfe 1","postalCode":"10115","city":"Berlin","country":"DE"},
                 "shippingRateId":"%s","paymentMethod":"PAYMENT_BANK_TRANSFER","termsAccepted":true,
                 "invoice":{"name":"Hans M\u00fcller","taxCode":"12345678901"}}
                """.formatted(shop.shippingRate))
                        .andExpect(status().isCreated()));
        shop.staff(post(ADMIN + "/orders/" + order.get("id").asString() + "/payment"), "")
                .andExpect(status().isOk());

        eventually(() -> documents().andExpect(jsonPath("$.total").value(1)));
        JsonNode invoice = document(0);
        assertThat(invoice.get("vatSummary").get(0).get("foreignVat").asBoolean())
                .isTrue();
        assertThat(invoice.get("vat").decimalValue()).isEqualByComparingTo("4.14");
        assertThat(text(BILLING + "/documents/" + invoice.get("id").asString() + "/xml"))
                .contains("<CodiceDestinatario>XXXXXXX</CodiceDestinatario>")
                .contains("<IdPaese>DE</IdPaese><IdCodice>12345678901</IdCodice>")
                .contains("<Natura>N3.2</Natura><ImponibileImporto>21.76</ImponibileImporto><Imposta>0.00</Imposta>")
                .contains("<TipoDato>OSS</TipoDato>")
                .contains("<ImportoTotaleDocumento>25.90</ImportoTotaleDocumento>");
    }

    @Test
    void anActiveProviderSendsReadsTheOutcomeAndResendsAfterARejection() throws Exception {
        enableProvider();
        shop.paidOrder("anna@example.com", 1, PRIVATE_INVOICE);
        eventually(() -> documents().andExpect(jsonPath("$.total").value(1)));
        String url = BILLING + "/documents/" + document(0).get("id").asString();

        assertThat(exchange.sendDue()).isEqualTo(1);
        JsonNode sent = document(0);
        assertThat(sent.get("sdiStatus").asString()).isEqualTo("SENT");
        String file = sent.get("fileName").asString();
        assertThat(sdi.files.get(file)).contains("<IdCodice>09999999990</IdCodice>");
        shop.staff(post(url + "/transmission"), "").andExpect(status().isConflict());

        sdi.outcomes.put(file, new SdiOutcome(SdiStatus.REJECTED, "00305 partita IVA inesistente"));
        assertThat(exchange.refreshDue()).isZero();
        clock.advance(Duration.ofMinutes(11));
        assertThat(exchange.refreshDue()).isEqualTo(1);
        assertThat(document(0).get("sdiMessage").asString()).contains("00305");

        JsonNode corrected = shop.read(
                shop.staff(put(url + "/recipient"), """
                        {"name":"Anna Rossi","taxCode":"%s",
                         "address":{"line":"Via Po 2","postalCode":"10100","city":"Torino","province":"TO","country":"IT"}}
                        """.formatted(TAX_CODE)).andExpect(status().isOk()));
        assertThat(corrected.get("sdiStatus").asString()).isEqualTo("READY");
        assertThat(corrected.get("number")).isEqualTo(sent.get("number"));
        assertThat(corrected.get("fileName")).isNotEqualTo(sent.get("fileName"));
        shop.staff(post(url + "/transmission"), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sdiStatus").value("SENT"));
        sdi.outcomes.put(corrected.get("fileName").asString(), new SdiOutcome(SdiStatus.DELIVERED, null));
        clock.advance(Duration.ofMinutes(11));
        assertThat(exchange.refreshDue()).isEqualTo(1);
        shop.staff(get(url), "").andExpect(jsonPath("$.sdiStatus").value("DELIVERED"));
    }

    @Test
    void aProviderProblemKeepsTheDocumentReadyAndRetriesLater() throws Exception {
        enableProvider();
        sdi.failure = new EInvoiceException("Aruba non risponde", false);
        shop.paidOrder("anna@example.com", 1, PRIVATE_INVOICE);
        eventually(() -> documents().andExpect(jsonPath("$.total").value(1)));

        assertThat(exchange.sendDue()).isZero();
        assertThat(document(0).get("sdiStatus").asString()).isEqualTo("READY");
        assertThat(document(0).get("sdiMessage").asString()).isEqualTo("Aruba non risponde");
        sdi.failure = null;
        assertThat(exchange.sendDue()).isZero();
        clock.advance(Duration.ofMinutes(31));
        assertThat(exchange.sendDue()).isEqualTo(1);

        sdi.failure = new EInvoiceException("CAP errato", true);
        clock.advance(Duration.ofMinutes(1));
        shop.paidOrder("bruno@example.com", 1, PRIVATE_INVOICE);
        eventually(() -> documents().andExpect(jsonPath("$.total").value(2)));
        exchange.sendDue();
        assertThat(document(0).get("sdiStatus").asString()).isEqualTo("REJECTED");
    }

    @Test
    void withoutAProviderTheOutcomeIsWrittenByHand() throws Exception {
        shop.paidOrder("anna@example.com", 1, PRIVATE_INVOICE);
        eventually(() -> documents().andExpect(jsonPath("$.total").value(1)));
        String url = BILLING + "/documents/" + document(0).get("id").asString();

        shop.staff(post(url + "/transmission"), "")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BILLING_PROVIDER_MISSING"));
        shop.staff(put(url + "/outcome"), "{\"status\":\"SENT\"}").andExpect(status().isConflict());
        shop.staff(put(url + "/outcome"), "{\"status\":\"DELIVERED\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correctable").value(false));
    }

    @Test
    void incompleteDataLeaveAnIssueToFixWithoutUsingANumber() throws Exception {
        // Il checkout ferma i CAP sbagliati: qui l'ordine e' di prima che li controllasse.
        JsonNode order = shop.order("anna@example.com", 1, "PAYMENT_BANK_TRANSFER", PRIVATE_INVOICE, null);
        String id = order.get("id").asString();
        jdbc.update("update shop_order set bill_postal_code = '101' where id = ?", UUID.fromString(id));
        shop.staff(post("/api/v1/shop-admin/orders/" + id + "/payment"), "").andExpect(status().isOk());
        eventually(() -> issues().andExpect(jsonPath("$", hasSize(1))));
        JsonNode issue = shop.read(issues()).get(0);
        assertThat(issue.get("message").asString()).contains("CAP");

        shop.staff(post(BILLING + "/issues/" + issue.get("id").asString() + "/retry"), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        shop.staff(post(BILLING + "/documents"), """
                        {"orderNumber":"W-00001","recipient":{"name":"Anna Rossi","taxCode":"%s",
                         "address":{"line":"Via Po 1","postalCode":"10100","city":"Torino","country":"IT"}}}
                        """.formatted(TAX_CODE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number", startsWith("1/")));
        issues().andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void theCheckoutRefusesAWrongVatId() throws Exception {
        String cart = shop.checkout(1);
        shop.customer(post(SHOP + "/carts/" + cart + "/orders"), """
                        {"email":"a@example.com","firstName":"Anna","lastName":"Rossi","deliveryMethod":"SHIPPING",
                         "shippingAddress":{"line":"Via Po 1","postalCode":"10100","city":"Torino","country":"IT"},
                         "shippingRateId":"%s","paymentMethod":"PAYMENT_BANK_TRANSFER","termsAccepted":true,
                         "invoice":{"name":"Rossi","vatId":"01234567890"}}
                        """.formatted(shop.shippingRate))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SHOP_INVALID_INVOICE_DATA"));
    }

    @Test
    void seriesContinueAnotherProgramAndCanBelongToAStorefront() throws Exception {
        JsonNode series = shop.read(shop.staff(get(BILLING + "/series"), "").andExpect(jsonPath("$", hasSize(2))));
        JsonNode invoices = series.get(0).get("type").asString().equals("INVOICE") ? series.get(0) : series.get(1);
        String url = BILLING + "/series/" + invoices.get("id").asString();

        shop.staff(put(url), series("Fatture", null, "{n}/{yyyy}", "120"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preview", startsWith("120/")));
        shop.staff(post(BILLING + "/series"), series("Doppia", null, "A{n}/{yyyy}", null))
                .andExpect(status().isUnprocessableContent());
        shop.staff(post(BILLING + "/series"), series("Senza anno", shop.storefront, "WEB{n}", null))
                .andExpect(status().isUnprocessableContent());
        shop.staff(delete(url), "").andExpect(status().isUnprocessableContent());
        shop.staff(post(BILLING + "/series"), series("Web", shop.storefront, "WEB{n}/{yyyy}", null))
                .andExpect(status().isCreated());

        shop.paidOrder("anna@example.com", 1, PRIVATE_INVOICE);

        eventually(() -> documents().andExpect(jsonPath("$.items[0].number", startsWith("WEB1/"))));
    }

    @Test
    void theSettingsAreCheckedAndProtected() throws Exception {
        settings("01234567890").andExpect(status().isUnprocessableContent());
        mvc.perform(get(BILLING + "/documents").with(TestTokens.staffOf(shop.tenant, "STOREFRONT_MANAGE")))
                .andExpect(status().isForbidden());
        RequestPostProcessor accountant = TestTokens.staffOf(shop.tenant, "INVOICES_READ");
        mvc.perform(get(BILLING + "/documents").with(accountant)).andExpect(status().isOk());
        mvc.perform(post(BILLING + "/documents")
                        .with(accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderNumber\":\"W-00001\"}"))
                .andExpect(status().isForbidden());
        shop.staff(get(BILLING + "/receipts?from=2020-01-01&to=2022-01-01"), "")
                .andExpect(status().isUnprocessableContent());
        shop.staff(get(BILLING + "/receipts" + PERIOD), "")
                .andExpect(jsonPath("$.total").value(0));
    }

    // --- supporto ------------------------------------------------------------------------------

    @FunctionalInterface
    private interface Check {
        void run() throws Exception;
    }

    /** Gli eventi si lavorano in un altro thread. */
    private static void eventually(Check check) {
        await().atMost(Duration.ofSeconds(10))
                .pollInterval(Duration.ofMillis(50))
                .untilAsserted(check::run);
    }

    private void enableProvider() throws Exception {
        shop.staff(put("/api/v1/extensions/EINVOICE_FAKE"), "{\"enabled\":true,\"settings\":{}}")
                .andExpect(status().isOk());
    }

    private ResultActions settings(String vatId) throws Exception {
        return shop.staff(put(BILLING + "/settings"), """
                {"seller":{"name":"Moda S.r.l.","vatId":"%s","regime":"RF01","line":"Via Roma 1",
                 "postalCode":"20100","city":"Milano","province":"MI"},
                 "receiptsEnabled":true,"autoSend":true,"stampDuty":true,"zeroRateNature":"N2.2"}
                """.formatted(vatId.isEmpty() ? "IT12345678903" : vatId));
    }

    private static String series(String name, UUID storefront, String pattern, String nextNumber) {
        return """
                {"name":"%s","type":"INVOICE","storefrontId":%s,"pattern":"%s","yearlyReset":true,"nextNumber":%s}
                """.formatted(name, storefront == null ? "null" : "\"" + storefront + "\"", pattern, nextNumber);
    }

    private void refund(JsonNode order, String amount) throws Exception {
        shop.staff(
                        post(ADMIN + "/orders/" + order.get("id").asString() + "/refunds"),
                        "{\"amount\":" + amount + ",\"reason\":\"Taglia sbagliata\"}")
                .andExpect(status().isOk());
    }

    private String period() {
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneId.of("Europe/Rome"));
        return "?from=" + today.minusDays(30) + "&to=" + today.plusDays(1);
    }

    private ResultActions receipts() throws Exception {
        return shop.staff(get(BILLING + "/receipts" + period()), "").andExpect(status().isOk());
    }

    private ResultActions documents() throws Exception {
        return shop.staff(get(BILLING + "/documents"), "").andExpect(status().isOk());
    }

    private ResultActions issues() throws Exception {
        return shop.staff(get(BILLING + "/issues"), "").andExpect(status().isOk());
    }

    /** Documento completo nella posizione data dell'elenco (zero = il piu' recente). */
    private JsonNode document(int index) throws Exception {
        String id = shop.read(documents()).get("items").get(index).get("id").asString();
        return shop.read(shop.staff(get(BILLING + "/documents/" + id), "").andExpect(status().isOk()));
    }

    private String text(String url) throws Exception {
        return shop.staff(get(url), "")
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }
}
