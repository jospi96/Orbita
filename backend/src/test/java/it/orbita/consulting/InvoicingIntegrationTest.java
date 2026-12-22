package it.orbita.consulting;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.billing.dto.BillingSettingsDto;
import it.orbita.billing.dto.SellerDto;
import it.orbita.billing.service.BillingSettingsService;
import it.orbita.consulting.dto.ClientContactDto;
import it.orbita.consulting.dto.ClientInvoiceRequest;
import it.orbita.consulting.dto.ClientRequest;
import it.orbita.consulting.dto.ConfirmationRequest;
import it.orbita.consulting.dto.HoursAnswerRequest;
import it.orbita.consulting.dto.InvoiceCreditRequest;
import it.orbita.consulting.dto.ProjectLineRequest;
import it.orbita.consulting.dto.ProjectRequest;
import it.orbita.consulting.dto.ServiceVatDto;
import it.orbita.consulting.dto.TimeEntryDto;
import it.orbita.consulting.dto.TimesheetRequest;
import it.orbita.consulting.model.WorkUnit;
import it.orbita.consulting.service.ClientCompanyService;
import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;
import it.orbita.workforce.dto.DecisionRequest;
import it.orbita.workforce.dto.EmployeeRequest;
import it.orbita.workforce.model.EmployeeKind;
import it.orbita.workforce.service.EmployeeService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Dalle ore approvate alla fattura elettronica, attraverso le API. Oggi e' il 10 marzo 2027. */
@SpringBootTest(properties = "orbita.shop.base-url=https://orbita.example")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InvoicingIntegrationTest {

    private static final String API = "/api/v1/consulting";
    private static final String BILLING = "/api/v1/billing/documents/{id}";
    private static final String MARCH = API + "/my-timesheets/2027-03-01";
    private static final LocalDate MONTH = LocalDate.of(2027, 3, 1);

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-03-10T09:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    TenantService tenants;

    @Autowired
    UserService users;

    @Autowired
    EmployeeService employees;

    @Autowired
    ClientCompanyService clients;

    @Autowired
    BillingSettingsService billing;

    @Autowired
    JdbcTemplate jdbc;

    private UUID company;
    private UUID client;
    private UUID ada;
    private RequestPostProcessor adaToken;
    private RequestPostProcessor manager;
    private RequestPostProcessor accountant;

    @BeforeEach
    void createCompany() {
        company = tenants.create(new CreateTenantRequest("Fatture " + UUID.randomUUID(), Sector.CONSULTING, Set.of()))
                .id();
        manager = TestTokens.staffOf(company, "PERSONNEL_MANAGE", "CONSULTING_MANAGE");
        accountant = TestTokens.staffOf(company, "CONSULTING_BILLING", "INVOICES_READ");
        TenantContext.runAs(company, () -> {
            UUID user = users.addMember(new CreateUserRequest(
                            "ada@" + company + ".example", "Ada", "Password-molto-lunga-1", Set.of(SystemRole.ADMIN)))
                    .userId();
            ada = employees
                    .create(new EmployeeRequest(
                            EmployeeKind.EMPLOYEE,
                            "Ada",
                            "Prova",
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            user,
                            null,
                            true))
                    .id();
            adaToken = TestTokens.userOf(company, user, "TIMESHEET_OWN");
            client = clients.create(client("Acme", null)).id();
            billing.update(settings("IT60 X054 2811 1010 0000 0123 456"));
        });
    }

    @Test
    void approvedHoursBecomeAnElectronicInvoiceAndACreditNoteFreesThem() throws Exception {
        JsonNode project = project(false, line(WorkUnit.HOUR, "33.33", "100"));
        UUID work = UUID.fromString(project.at("/lines/0/id").asString());
        UUID sheet = submitHours(work, "7.5");
        proposals()
                .andExpect(jsonPath("$.proposals[0].waitingHours").value(7.5))
                .andExpect(jsonPath("$.proposals[0].lines.length()").value(0));
        decide(sheet, true).andExpect(status().isOk());

        String key = proposals()
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.proposals[0].lines.length()").value(1))
                .andExpect(jsonPath("$.proposals[0].lines[0].amount").value(249.98))
                .andExpect(jsonPath("$.proposals[0].dueOn").value("2027-04-30"))
                .andReturn()
                .getResponse()
                .getContentAsString()
                .replaceAll(".*\"key\":\"([^\"]+)\".*", "$1");
        ClientInvoiceRequest request =
                new ClientInvoiceRequest(client, MONTH, List.of(key), "Prestazioni di marzo 2027");
        call(post(API + "/invoices"), manager, request).andExpect(status().isForbidden());
        JsonNode invoice = read(call(post(API + "/invoices"), accountant, request)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number").value("1/2027"))
                .andExpect(jsonPath("$.taxable").value(249.98))
                .andExpect(jsonPath("$.total").value(304.98))
                .andExpect(jsonPath("$.sdiStatus").value("READY")));

        UUID document = UUID.fromString(invoice.get("documentId").asString());
        assertThat(new String(download(document, "/xml"), StandardCharsets.UTF_8))
                .contains("<Causale>Prestazioni di marzo 2027</Causale>")
                .contains("<DatiOrdineAcquisto><IdDocumento>PO-7</IdDocumento></DatiOrdineAcquisto>")
                .contains("<Quantita>7.50</Quantita><UnitaMisura>ore</UnitaMisura>")
                .contains("<PrezzoUnitario>33.33000000</PrezzoUnitario><PrezzoTotale>249.97500000</PrezzoTotale>")
                .contains("<ImponibileImporto>249.98</ImponibileImporto><Imposta>55.00</Imposta>")
                .contains("<ModalitaPagamento>MP05</ModalitaPagamento>"
                        + "<DataScadenzaPagamento>2027-04-30</DataScadenzaPagamento>"
                        + "<ImportoPagamento>304.98</ImportoPagamento><IBAN>IT60X0542811101000000123456</IBAN>");
        assertThat(pdfText(download(document, "/pdf")))
                .contains("Prestazioni di marzo 2027", "7,5 ore", "Da pagare entro il 30/04/2027")
                .doesNotContain("Ordine null");

        // Fatturate: non si riaprono, non si fatturano due volte e la riga non sparisce.
        proposals().andExpect(jsonPath("$.proposals.length()").value(0));
        call(post(API + "/invoices"), accountant, request)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONSULTING_PROPOSAL_CHANGED"));
        decide(sheet, false)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONSULTING_ALREADY_INVOICED"));
        call(
                        put(API + "/projects/{id}", project.get("id").asString()),
                        manager,
                        request(
                                false,
                                new ProjectLineRequest(
                                        work,
                                        ada,
                                        "Sviluppo",
                                        WorkUnit.DAY,
                                        new BigDecimal("300"),
                                        new BigDecimal("10"),
                                        null,
                                        null,
                                        null)))
                .andExpect(status().isConflict());

        String credit = API + "/invoices/" + invoice.get("id").asString() + "/credit";
        JsonNode credited = read(call(post(credit), accountant, new InvoiceCreditRequest("Tariffa sbagliata"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creditNumber").value("NC1/2027")));
        call(post(credit), accountant, new InvoiceCreditRequest("Ancora")).andExpect(status().isConflict());
        assertThat(new String(
                        download(UUID.fromString(credited.get("creditId").asString()), "/xml"), StandardCharsets.UTF_8))
                .contains("<TipoDocumento>TD04</TipoDocumento>")
                .contains("<Causale>Tariffa sbagliata</Causale>")
                .contains("<DatiFattureCollegate><IdDocumento>1/2027</IdDocumento>");
        proposals().andExpect(jsonPath("$.proposals[0].lines.length()").value(1));
        decide(sheet, false).andExpect(status().isOk());
    }

    @Test
    void daysFeesAndDeliveriesFollowTheirOwnRules() throws Exception {
        JsonNode project = project(
                false,
                line(WorkUnit.DAY, "400", "20"),
                new ProjectLineRequest(
                        null,
                        null,
                        "Assistenza",
                        WorkUnit.MONTH,
                        new BigDecimal("500"),
                        new BigDecimal("2"),
                        LocalDate.of(2027, 1, 15),
                        null,
                        null),
                delivery("Consegna di marzo", "1000", LocalDate.of(2027, 3, 20)),
                delivery("Consegna di aprile", "2000", LocalDate.of(2027, 4, 1)),
                delivery("Senza data", "3000", null));
        decide(submitHours(UUID.fromString(project.at("/lines/0/id").asString()), "8", "4"), true);

        JsonNode lines = read(proposals()).at("/proposals/0/lines");
        assertThat(IntStream.range(0, lines.size())
                        .mapToObj(lines::get)
                        .map(line -> line.get("description").asString() + " "
                                + line.get("month").asString("-") + " "
                                + line.get("amount")
                                        .decimalValue()
                                        .stripTrailingZeros()
                                        .toPlainString() + " "
                                + line.get("suggested").asBoolean()))
                .containsExactly(
                        "Sviluppo 2027-03-01 600 true",
                        "Assistenza 2027-01-01 500 true",
                        "Assistenza 2027-02-01 500 true",
                        "Consegna di marzo - 1000 true",
                        "Senza data - 3000 false");
        List<String> keys = IntStream.range(0, lines.size())
                .mapToObj(i -> lines.get(i).get("key").asString())
                .toList();

        // Cliente estero: niente IVA, con la natura.
        call(
                        put(API + "/clients/{id}", client),
                        manager,
                        client("Acme", new ServiceVatDto(BigDecimal.ZERO, null, null)))
                .andExpect(status().is4xxClientError());
        call(
                        put(API + "/clients/{id}", client),
                        manager,
                        client("Acme", new ServiceVatDto(BigDecimal.ZERO, "N2.1", "Art. 7-ter DPR 633/72")))
                .andExpect(status().isOk());
        JsonNode invoice = read(call(
                        post(API + "/invoices"),
                        accountant,
                        new ClientInvoiceRequest(client, MONTH, keys.subList(0, 3), "Prestazioni"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(1600.00)));
        assertThat(new String(
                        download(UUID.fromString(invoice.get("documentId").asString()), "/xml"),
                        StandardCharsets.UTF_8))
                .contains("<Natura>N2.1</Natura>", "Art. 7-ter DPR 633/72", "<BolloVirtuale>SI</BolloVirtuale>");
        proposals().andExpect(jsonPath("$.proposals[0].lines.length()").value(2));
        call(get(API + "/invoices"), accountant, null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].clientName").value("Acme"));
    }

    @Test
    void theClientConfirmsTheHoursBeforeTheInvoice() throws Exception {
        JsonNode project = project(true, line(WorkUnit.HOUR, "50", "100"));
        UUID work = UUID.fromString(project.at("/lines/0/id").asString());
        UUID projectId = UUID.fromString(project.get("id").asString());
        UUID sheet = submitHours(work, "8");
        decide(sheet, true);

        JsonNode proposal = read(proposals()
                        .andExpect(jsonPath("$.proposals[0].lines[0].hold").value("CONFIRMATION_NEEDED")))
                .at("/proposals/0");
        ClientInvoiceRequest invoice = new ClientInvoiceRequest(
                client, MONTH, List.of(proposal.at("/lines/0/key").asString()), "Prestazioni");
        call(post(API + "/invoices"), accountant, invoice).andExpect(status().isUnprocessableContent());

        String first = ask(projectId);
        mvc.perform(get("/api/public/hours/{token}", first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientName").value("Acme"))
                .andExpect(jsonPath("$.rows[0].employeeName").value("Ada Prova"))
                .andExpect(jsonPath("$.rows[0].rate").doesNotExist())
                .andExpect(jsonPath("$.total").value(8.0));
        proposals().andExpect(jsonPath("$.proposals[0].lines[0].hold").value("CONFIRMATION_PENDING"));
        answer(first, false, "Il primo eravamo chiusi")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISPUTED"));
        answer(first, true, null).andExpect(status().isConflict());
        proposals()
                .andExpect(jsonPath("$.proposals[0].lines[0].hold").value("HOURS_DISPUTED"))
                .andExpect(jsonPath("$.proposals[0].confirmations[0].note").value("Il primo eravamo chiusi"));

        // Ore corrette: la conferma si chiede di nuovo e il link vecchio non vale piu'.
        decide(sheet, false).andExpect(status().isOk());
        decide(submitHours(work, "6"), true);
        proposals().andExpect(jsonPath("$.proposals[0].lines[0].hold").value("CONFIRMATION_NEEDED"));
        String second = ask(projectId);
        mvc.perform(get("/api/public/hours/{token}", first)).andExpect(status().isNotFound());

        // Se cambiano ancora dopo la richiesta, il cliente non puo' confermare quelle vecchie.
        decide(sheet, false);
        answer(second, true, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONSULTING_HOURS_CHANGED"));
        decide(submitHours(work, "6"), true);
        answer(second, true, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        call(post(API + "/invoices"), accountant, invoice)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taxable").value(300.00));
        assertThat(jdbc.queryForList(
                        "select subject from notification where tenant_id = ? and subject like 'Acme %'",
                        String.class, company))
                .contains("Acme non ha confermato le ore di marzo 2027", "Acme ha confermato le ore di marzo 2027");
    }

    @Test
    void missingDataAndWrongAccountsStopTheInvoice() throws Exception {
        UUID bare = TenantContext.callAs(
                company,
                () -> clients.create(new ClientRequest(
                                "Nuda", null, null, null, null, null, null, null, null, "IT", 30, false, null, null,
                                true, List.of()))
                        .id());
        JsonNode project = read(call(
                        post(API + "/projects"),
                        manager,
                        new ProjectRequest(
                                bare,
                                null,
                                "Portale",
                                null,
                                null,
                                null,
                                null,
                                false,
                                List.of(new ProjectLineRequest(
                                        null,
                                        null,
                                        "Analisi",
                                        WorkUnit.FIXED,
                                        BigDecimal.TEN,
                                        BigDecimal.ONE,
                                        null,
                                        MONTH,
                                        null))))
                .andExpect(status().isCreated()));
        proposals()
                .andExpect(jsonPath("$.proposals[0].missing.length()").value(4))
                .andExpect(jsonPath("$.proposals[0].dueOn").value("2027-04-09"));
        call(
                        post(API + "/invoices"),
                        accountant,
                        new ClientInvoiceRequest(
                                bare, MONTH, List.of(project.at("/lines/0/id").asString()), "Analisi"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("partita IVA")));
        RequestPostProcessor owner = TestTokens.staffOf(company, "INVOICES_MANAGE", "INVOICES_READ");
        call(put("/api/v1/billing/settings"), owner, settings("IT60X0542811101000000123457"))
                .andExpect(status().isUnprocessableContent());
        call(get("/api/v1/billing/providers"), owner, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("E_INVOICING"));
        call(put("/api/v1/billing/providers/payment-bank-transfer"), owner, java.util.Map.of("enabled", true))
                .andExpect(status().is4xxClientError());
    }

    // --- supporto ------------------------------------------------------------------------------

    private static BillingSettingsDto settings(String iban) {
        return new BillingSettingsDto(
                new SellerDto(
                        "Consulenza S.r.l.",
                        "01234567897",
                        null,
                        "RF01",
                        "Via Torino 5",
                        "20123",
                        "Milano",
                        "MI",
                        null,
                        null),
                false,
                false,
                true,
                "N2.2",
                null,
                iban);
    }

    private static ClientRequest client(String name, @Nullable ServiceVatDto vat) {
        return new ClientRequest(
                name,
                "12345678903",
                null,
                null,
                null,
                "Via Roma 1",
                "20100",
                "Milano",
                "MI",
                "IT",
                30,
                true,
                vat,
                null,
                true,
                List.of(new ClientContactDto("Bruna Neri", "Acquisti", "bruna@acme.example", null)));
    }

    private ProjectLineRequest line(WorkUnit unit, String rate, String budget) {
        return new ProjectLineRequest(
                null, ada, "Sviluppo", unit, new BigDecimal(rate), new BigDecimal(budget), null, null, null);
    }

    private static ProjectLineRequest delivery(String description, String amount, @Nullable LocalDate on) {
        return new ProjectLineRequest(
                null, null, description, WorkUnit.FIXED, new BigDecimal(amount), BigDecimal.ONE, null, on, null);
    }

    private ProjectRequest request(boolean confirm, ProjectLineRequest... lines) {
        return new ProjectRequest(client, null, "Portale", "PO-7", null, null, null, confirm, List.of(lines));
    }

    private JsonNode project(boolean confirm, ProjectLineRequest... lines) throws Exception {
        return read(
                call(post(API + "/projects"), manager, request(confirm, lines)).andExpect(status().isCreated()));
    }

    /** Scrive e manda le ore di marzo, un giorno per valore. */
    private UUID submitHours(UUID work, String... days) throws Exception {
        List<TimeEntryDto> entries = IntStream.range(0, days.length)
                .mapToObj(i -> new TimeEntryDto(MONTH.plusDays(i), work, new BigDecimal(days[i])))
                .toList();
        call(put(MARCH), adaToken, new TimesheetRequest(entries)).andExpect(status().isOk());
        return UUID.fromString(
                read(call(post(MARCH + "/submit"), adaToken, null).andExpect(status().isOk()))
                        .get("id")
                        .asString());
    }

    private ResultActions decide(UUID sheet, boolean approved) throws Exception {
        return call(
                post(API + "/team-timesheets/{id}/decision", sheet),
                manager,
                new DecisionRequest(approved, approved ? null : "Da rivedere"));
    }

    private ResultActions proposals() throws Exception {
        return call(get(API + "/invoice-proposals").param("month", MONTH.toString()), accountant, null)
                .andExpect(status().isOk());
    }

    /** Chiede la conferma e restituisce il segreto del link spedito. */
    private String ask(UUID project) throws Exception {
        call(
                        post(API + "/hours-confirmations"),
                        accountant,
                        new ConfirmationRequest(project, MONTH, "Bruna Neri", "bruna@acme.example"))
                .andExpect(status().isNoContent());
        String link = read(proposals()).at("/proposals/0/confirmations/0/link").asString();
        Matcher matcher = Pattern.compile("https://orbita\\.example/ore/(.+)").matcher(link);
        assertThat(matcher.matches()).isTrue();
        return matcher.group(1);
    }

    private ResultActions answer(String token, boolean confirmed, @Nullable String note) throws Exception {
        return mvc.perform(post("/api/public/hours/{token}/answer", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new HoursAnswerRequest(confirmed, "Bruna Neri", note))));
    }

    private byte[] download(UUID document, String file) throws Exception {
        return call(get(BILLING + file, document), accountant, null)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
    }

    private static String pdfText(byte[] pdf) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private ResultActions call(MockHttpServletRequestBuilder request, RequestPostProcessor token, @Nullable Object body)
            throws Exception {
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        return mvc.perform(request.with(token));
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
