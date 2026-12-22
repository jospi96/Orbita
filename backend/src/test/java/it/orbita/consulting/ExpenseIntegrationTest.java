package it.orbita.consulting;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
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

import it.orbita.billing.dto.BillingSettingsDto;
import it.orbita.billing.dto.SellerDto;
import it.orbita.billing.service.BillingSettingsService;
import it.orbita.consulting.dto.ClientContactDto;
import it.orbita.consulting.dto.ClientInvoiceRequest;
import it.orbita.consulting.dto.ClientRequest;
import it.orbita.consulting.dto.InvoiceCreditRequest;
import it.orbita.consulting.dto.ProjectLineRequest;
import it.orbita.consulting.dto.ProjectRequest;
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
import it.orbita.workforce.dto.ExpenseItemRequest;
import it.orbita.workforce.dto.ExpenseReportRequest;
import it.orbita.workforce.dto.ExpenseSettingsDto;
import it.orbita.workforce.dto.ReimburseRequest;
import it.orbita.workforce.model.EmployeeKind;
import it.orbita.workforce.model.ExpenseKind;
import it.orbita.workforce.model.TripArea;
import it.orbita.workforce.service.EmployeeService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Dalla nota spese del consulente al rimborso e al riaddebito al cliente, attraverso le API. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ExpenseIntegrationTest {

    private static final String WORKFORCE = "/api/v1/workforce";
    private static final String MINE = WORKFORCE + "/my-expenses";
    private static final String CONSULTING = "/api/v1/consulting";
    private static final byte[] PDF = "%PDF-1.4 ricevuta".getBytes(StandardCharsets.US_ASCII);

    /** Mese scorso: una fattura non si fa per un mese futuro. */
    private static final LocalDate MONTH = LocalDate.now().minusMonths(1).withDayOfMonth(1);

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

    private UUID company;
    private UUID client;
    private UUID ada;
    private RequestPostProcessor adaToken;
    private RequestPostProcessor manager;
    private RequestPostProcessor accountant;

    @BeforeEach
    void createCompany() throws Exception {
        company = tenants.create(new CreateTenantRequest("Spese " + UUID.randomUUID(), Sector.CONSULTING, Set.of()))
                .id();
        manager = TestTokens.staffOf(company, "PERSONNEL_MANAGE", "CONSULTING_MANAGE");
        accountant = TestTokens.staffOf(company, "CONSULTING_BILLING", "INVOICES_READ", "EXPENSES_MANAGE");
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
            adaToken = TestTokens.userOf(company, user, "EXPENSES_OWN");
            client = clients.create(client()).id();
            billing.update(billingSettings());
        });
        rules(true).andExpect(status().isOk());
    }

    @Test
    void anApprovedTripIsReimbursedAndChargedToTheClient() throws Exception {
        UUID project = project();
        JsonNode created = read(call(
                        post(MINE),
                        adaToken,
                        report(
                                project,
                                "2",
                                item(ExpenseKind.LODGING, "100.00", null, true, true),
                                item(ExpenseKind.TAXI, "20.00", null, false, false),
                                item(ExpenseKind.CAR, null, "100.0", false, true)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.allowance").value(60))
                .andExpect(jsonPath("$.items[2].amount").value(45))
                .andExpect(jsonPath("$.total").value(225))
                .andExpect(jsonPath("$.rebillable").value(145))
                // Il taxi in contanti e' tassato; l'indennita' resta sotto il limite ridotto di un terzo.
                .andExpect(jsonPath("$.taxable").value(20)));
        String id = created.get("id").asString();

        call(post(MINE + "/{id}/submit", id), adaToken, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("Manca la ricevuta")));
        String lodging = created.at("/items/0/id").asString();
        upload(id, lodging, "non un pdf".getBytes(StandardCharsets.US_ASCII))
                .andExpect(status().isUnprocessableContent());
        upload(id, lodging, PDF).andExpect(status().isOk());
        upload(id, created.at("/items/1/id").asString(), PDF)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[1].receiptName").value("hotel.pdf"));
        call(post(MINE + "/{id}/submit", id), adaToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
        call(delete(MINE + "/{id}", id), adaToken, null).andExpect(status().isConflict());
        proposals().andExpect(jsonPath("$.proposals.length()").value(0));

        call(get(WORKFORCE + "/team-expenses"), adaToken, null).andExpect(status().isForbidden());
        call(get(WORKFORCE + "/team-expenses"), manager, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].employeeName").value("Ada Prova"));
        assertThat(call(get(WORKFORCE + "/expenses/{id}/items/{item}/receipt", id, lodging), manager, null)
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsByteArray())
                .isEqualTo(PDF);
        decide(id, true).andExpect(status().isOk());

        String key = read(proposals()
                        .andExpect(jsonPath("$.proposals[0].lines.length()").value(1))
                        .andExpect(jsonPath("$.proposals[0].lines[0].amount").value(145)))
                .at("/proposals/0/lines/0/key")
                .asString();
        ClientInvoiceRequest invoice = new ClientInvoiceRequest(client, MONTH, List.of(key), "Trasferta");
        JsonNode issued = read(call(post(CONSULTING + "/invoices"), accountant, invoice)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taxable").value(145)));
        call(post(CONSULTING + "/invoices"), accountant, invoice).andExpect(status().isConflict());
        proposals().andExpect(jsonPath("$.proposals.length()").value(0));
        decide(id, false)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("nota di credito")));

        call(get(WORKFORCE + "/expenses"), accountant, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("APPROVED"));
        ReimburseRequest paid = new ReimburseRequest(List.of(UUID.fromString(id)), LocalDate.now());
        call(post(WORKFORCE + "/expenses/reimburse"), adaToken, paid).andExpect(status().isForbidden());
        call(post(WORKFORCE + "/expenses/reimburse"), accountant, paid).andExpect(status().isNoContent());
        call(post(WORKFORCE + "/expenses/reimburse"), accountant, paid).andExpect(status().isConflict());

        call(
                        post(
                                CONSULTING + "/invoices/{id}/credit",
                                issued.get("id").asString()),
                        accountant,
                        new InvoiceCreditRequest("Spesa sbagliata"))
                .andExpect(status().isOk());
        proposals().andExpect(jsonPath("$.proposals[0].lines[0].key").value(key));
    }

    @Test
    void marginsCountTheExpenses() throws Exception {
        rules(false);
        UUID project = project();
        String id = read(call(
                        post(MINE),
                        adaToken,
                        report(
                                project,
                                "0",
                                item(ExpenseKind.TRANSPORT, "80.00", null, true, true),
                                item(ExpenseKind.OTHER, "20.00", null, true, false))))
                .get("id")
                .asString();
        call(post(MINE + "/{id}/submit", id), adaToken, null).andExpect(status().isOk());
        decide(id, true).andExpect(status().isOk());
        JsonNode table = read(margin("SALARIES_MANAGE").andExpect(status().isOk()));
        List<String> columns = table.get("columns")
                .valueStream()
                .map(c -> c.get("label").asString())
                .toList();
        JsonNode totals = table.get("totals");
        assertThat(totals.get(columns.indexOf("Ricavi")).asString()).isEqualTo("80.00");
        assertThat(totals.get(columns.indexOf("Costo")).asString()).isEqualTo("100.00");
        assertThat(totals.get(columns.indexOf("di cui spese")).asString()).isEqualTo("100.00");
    }

    @Test
    void aReportMustBeCoherent() throws Exception {
        call(post(MINE), adaToken, report(UUID.randomUUID(), "0", item(ExpenseKind.OTHER, "5.00", null, true, true)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("non ti e' assegnato")));
        call(post(MINE), adaToken, report(null, "4")).andExpect(status().is4xxClientError());
        call(post(MINE), adaToken, report(null, "0", item(ExpenseKind.MEALS, null, null, true, false)))
                .andExpect(status().isUnprocessableContent());
        call(post(MINE), adaToken, report(null, "0", item(ExpenseKind.CAR, null, null, true, false)))
                .andExpect(status().isUnprocessableContent());

        JsonNode draft =
                read(call(post(MINE), adaToken, report(null, "0", item(ExpenseKind.MEALS, "12.00", null, true, true)))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.rebillable").value(0)));
        String id = draft.get("id").asString();
        String meal = draft.at("/items/0/id").asString();
        upload(id, meal, PDF).andExpect(status().isOk());
        // La modifica tiene la spesa, con la sua ricevuta.
        ExpenseItemRequest same = new ExpenseItemRequest(
                UUID.fromString(meal), MONTH, ExpenseKind.MEALS, "Pranzo", new BigDecimal("15.00"), null, true, false);
        call(put(MINE + "/{id}", id), adaToken, report(null, "0", same))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(meal))
                .andExpect(jsonPath("$.items[0].receiptName").value("hotel.pdf"))
                .andExpect(jsonPath("$.total").value(15));
        call(put(MINE + "/{id}", id), adaToken, report(null, "0")).andExpect(status().isOk());
        call(post(MINE + "/{id}/submit", id), adaToken, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("vuota")));
        call(delete(MINE + "/{id}", id), adaToken, null).andExpect(status().isNoContent());
        call(get(MINE), adaToken, null)
                .andExpect(jsonPath("$.reports.length()").value(0))
                .andExpect(jsonPath("$.settings.mileageRate").value(0.45));
    }

    // --- supporto ------------------------------------------------------------------------------

    private static ClientRequest client() {
        return new ClientRequest(
                "Acme",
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
                null,
                null,
                true,
                List.of(new ClientContactDto("Bruna Neri", "Acquisti", "bruna@acme.example", null)));
    }

    private static BillingSettingsDto billingSettings() {
        SellerDto seller = new SellerDto(
                "Consulenza S.r.l.", "01234567897", null, "RF01", "Via Torino 5", "20123", "Milano", "MI", null, null);
        return new BillingSettingsDto(seller, false, false, true, "N2.2", null, "IT60X0542811101000000123456");
    }

    private ResultActions rules(boolean receipts) throws Exception {
        return call(
                put(WORKFORCE + "/expenses/settings"),
                accountant,
                new ExpenseSettingsDto(
                        new BigDecimal("0.45"),
                        new BigDecimal("30"),
                        new BigDecimal("50"),
                        new BigDecimal("46.48"),
                        new BigDecimal("77.47"),
                        receipts));
    }

    private UUID project() throws Exception {
        ProjectLineRequest line = new ProjectLineRequest(
                null, ada, "Sviluppo", WorkUnit.HOUR, new BigDecimal("50"), new BigDecimal("100"), null, null, null);
        return UUID.fromString(read(call(
                                post(CONSULTING + "/projects"),
                                manager,
                                new ProjectRequest(
                                        client, null, "Portale", "PO-7", null, null, null, false, List.of(line)))
                        .andExpect(status().isCreated()))
                .get("id")
                .asString());
    }

    private static ExpenseItemRequest item(
            ExpenseKind kind, @Nullable String amount, @Nullable String km, boolean traceable, boolean rebillable) {
        return new ExpenseItemRequest(
                null,
                MONTH,
                kind,
                "Spesa " + kind,
                amount == null ? null : new BigDecimal(amount),
                km == null ? null : new BigDecimal(km),
                traceable,
                rebillable);
    }

    private static ExpenseReportRequest report(@Nullable UUID target, String days, ExpenseItemRequest... items) {
        return new ExpenseReportRequest(
                "Milano",
                TripArea.ITALY,
                "Milano",
                MONTH,
                MONTH.plusDays(1),
                target,
                new BigDecimal(days),
                List.of(items));
    }

    private ResultActions upload(String id, String item, byte[] content) throws Exception {
        return mvc.perform(multipart(MINE + "/{id}/items/{item}/receipt", id, item)
                .file(new MockMultipartFile("file", "hotel.pdf", "application/pdf", content))
                .with(adaToken));
    }

    private ResultActions decide(String id, boolean approved) throws Exception {
        return call(
                post(WORKFORCE + "/team-expenses/{id}/decision", id),
                manager,
                new DecisionRequest(approved, approved ? null : "Da rivedere"));
    }

    private ResultActions proposals() throws Exception {
        return call(get(CONSULTING + "/invoice-proposals").param("month", MONTH.toString()), accountant, null)
                .andExpect(status().isOk());
    }

    private ResultActions margin(String... more) throws Exception {
        String[] rights = Stream.concat(Stream.of("CONSULTING_MANAGE", "REPORTS_VIEW"), Arrays.stream(more))
                .toArray(String[]::new);
        return call(
                get(CONSULTING + "/reports/MARGIN_BY_PROJECT")
                        .param("from", MONTH.toString())
                        .param("to", MONTH.toString()),
                TestTokens.staffOf(company, rights),
                null);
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
