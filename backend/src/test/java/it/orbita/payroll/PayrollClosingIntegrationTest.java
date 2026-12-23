package it.orbita.payroll;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jspecify.annotations.Nullable;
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
import tools.jackson.databind.node.ObjectNode;

import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.payroll.dto.PayEntryRequest;
import it.orbita.payroll.dto.PayrollSettingsDto;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;
import it.orbita.workforce.dto.AgreementResponse;
import it.orbita.workforce.dto.ContractRequest;
import it.orbita.workforce.dto.EmployeeRequest;
import it.orbita.workforce.model.EmployeeKind;
import it.orbita.workforce.service.AgreementService;
import it.orbita.workforce.service.EmployeeService;
import it.orbita.workforce.service.PayService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Chiusura dei mesi, Libro unico, area del dipendente e correzioni. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PayrollClosingIntegrationTest {

    private static final String API = "/api/v1/payroll";
    private static final String JANUARY = API + "/months/2026-01-01";
    private static final String FEBRUARY = API + "/months/2026-02-01";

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
    AgreementService agreements;

    @Autowired
    PayService pay;

    private UUID company;
    private UUID ada;
    private UUID adaUser;
    private AgreementResponse agreement;
    private RequestPostProcessor payroll;

    @BeforeEach
    void createCompany() {
        company = tenants.create(new CreateTenantRequest("Paghe " + UUID.randomUUID(), Sector.CONSULTING, Set.of()))
                .id();
        payroll = TestTokens.staffOf(company, "PAYROLL_MANAGE");
        TenantContext.runAs(company, () -> {
            agreement = agreements.create(agreements.templates().getFirst().agreement());
            adaUser = users.addMember(new CreateUserRequest(
                            "ada@" + company + ".example",
                            "Ada",
                            "Password-molto-lunga-1",
                            Set.of(SystemRole.CONSULTANT)))
                    .userId();
            ada = hire("Ada", adaUser, "2500");
        });
    }

    @Test
    void aClosedMonthNeverChangesAndIsShownWhenPublished() throws Exception {
        call(put(API + "/settings"), payroll, settings(null, null)).andExpect(status().isUnprocessableContent());
        call(put(API + "/settings"), payroll, settings("Paghe Srl", "12345678901"))
                .andExpect(status().isOk());
        call(get(JANUARY + "/state"), payroll, null)
                .andExpect(jsonPath("$.state").value("OPEN"))
                .andExpect(jsonPath("$.official").value(true));
        call(get(JANUARY + "/register"), payroll, null).andExpect(status().isConflict());
        call(post(JANUARY + "/close"), payroll, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CLOSED"))
                .andExpect(jsonPath("$.reopenable").value(true));
        call(post(JANUARY + "/close"), payroll, null).andExpect(status().isConflict());
        call(get(API + "/months/2026-03-01/state"), payroll, null)
                .andExpect(jsonPath("$.blocked").value("Prima va chiuso febbraio 2026"));

        TenantContext.runAs(company, () -> hire("Bea", null, "2000"));
        call(get(JANUARY), payroll, null).andExpect(jsonPath("$.length()").value(1));
        call(get(FEBRUARY), payroll, null).andExpect(jsonPath("$.length()").value(2));
        JsonNode items = read(call(get(API + "/items"), payroll, null));
        PayEntryRequest entry =
                new PayEntryRequest(UUID.fromString(items.at("/0/id").asString()), null, null, BigDecimal.TEN);
        call(post(JANUARY + "/slips/{id}/entries", ada), payroll, entry).andExpect(status().isConflict());

        // La persona vede solo i mesi pubblicati, e solo i suoi.
        RequestPostProcessor mine = TestTokens.userOf(company, adaUser, "PAYSLIPS_OWN");
        call(get(API + "/mine"), mine, null).andExpect(jsonPath("$.length()").value(0));
        call(get(API + "/mine/2026-01-01/pdf"), mine, null).andExpect(status().isNotFound());
        call(post(JANUARY + "/publish"), payroll, null)
                .andExpect(jsonPath("$.state").value("PUBLISHED"))
                .andExpect(jsonPath("$.reopenable").value(false));
        call(post(JANUARY + "/reopen"), payroll, null).andExpect(status().isConflict());
        call(get(API + "/mine"), mine, null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].official").value(true))
                .andExpect(jsonPath("$[0].gross").value(2500.00));
        assertThat(text(API + "/mine/2026-01-01/pdf", mine))
                .contains("Paghe Srl")
                .doesNotContain("Prova senza valore");
        call(get(JANUARY), mine, null).andExpect(status().isForbidden());

        // Un foglio per il cedolino e uno per le presenze; la numerazione continua il mese dopo.
        assertThat(text(JANUARY + "/register", payroll)).contains("foglio 1").contains("foglio 2");
        call(post(FEBRUARY + "/close"), payroll, null).andExpect(status().isOk());
        assertThat(text(FEBRUARY + "/register", payroll)).contains("foglio 3").contains("foglio 6");
        call(post(FEBRUARY + "/reopen"), payroll, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("OPEN"));
        call(post(FEBRUARY + "/close"), payroll, null).andExpect(status().isOk());
        assertThat(text(FEBRUARY + "/register", payroll)).contains("foglio 3");
    }

    @Test
    void laterChangesGoToTheNextOpenMonth() throws Exception {
        call(post(JANUARY + "/close"), payroll, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.official").value(false));
        call(get(JANUARY + "/differences"), payroll, null)
                .andExpect(jsonPath("$.length()").value(0));
        TenantContext.runAs(company, () -> {
            UUID contract = pay.sheet(ada).contracts().getFirst().id();
            pay.updateContract(ada, contract, contract("2600"));
        });
        call(get(JANUARY + "/differences"), payroll, null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].closedGross").value(2500.00))
                .andExpect(jsonPath("$[0].difference").value(100.00));
        call(post(JANUARY + "/corrections"), payroll, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        call(get(JANUARY), payroll, null)
                .andExpect(jsonPath("$[0].totals.gross").value(2500.00));
        call(get(FEBRUARY), payroll, null)
                .andExpect(jsonPath("$[0].totals.gross").value(2700.00));
    }

    @Test
    void decemberOpensTheNextYear() throws Exception {
        for (int month = 1; month <= 12; month++) {
            call(post(API + "/months/{month}/close", LocalDate.of(2026, month, 1)), payroll, null)
                    .andExpect(status().isOk());
        }
        JsonNode december = read(call(get(API + "/months/2026-12-01/slips/{id}", ada), payroll, null));
        call(get(API + "/profiles/{id}/2027", ada), payroll, null)
                .andExpect(jsonPath("$.opening.severanceFund")
                        .value(december.get("severanceFund").asDouble()));
        call(get(API + "/months/2026-12-01/totals"), payroll, null)
                .andExpect(jsonPath("$.rows.length()").value(2))
                .andExpect(jsonPath("$.totals[3]").value("5000.00"));
        byte[] file = call(get(API + "/months/2026-12-01/totals/export?format=XLSX"), payroll, null)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        assertThat(new String(file, 0, 2, StandardCharsets.US_ASCII)).isEqualTo("PK");
    }

    @Test
    void thePensionFundGetsItsStatement() throws Exception {
        String pension = API + "/pension";
        JsonNode template =
                read(call(get(pension + "/fund-templates"), payroll, null)).get(0);
        String fund = read(call(post(pension + "/funds"), payroll, template).andExpect(status().isCreated()))
                .get("id")
                .asString();
        ObjectNode profile = (ObjectNode) read(call(get(API + "/profiles/{id}/2026", ada), payroll, null));
        profile.set(
                "pension",
                json.valueToTree(Map.of(
                        "fundId",
                        fund,
                        "from",
                        "2026-01-01",
                        "automatic",
                        false,
                        "employeePercent",
                        1.2,
                        "companyPercent",
                        2,
                        "severancePercent",
                        100)));
        call(put(API + "/profiles/{id}/2026", ada), payroll, profile).andExpect(status().isOk());
        call(delete(pension + "/funds/{id}", fund), payroll, null).andExpect(status().isConflict());
        call(get(JANUARY + "/slips/{id}", ada), payroll, null)
                .andExpect(jsonPath("$.pension.employee").value(30.00))
                .andExpect(jsonPath("$.pension.severance").value(172.69))
                .andExpect(jsonPath("$.details.year.severance").value(0.0))
                .andExpect(jsonPath("$.details.year.pension").value(80.0));

        String quarter = pension + "/reports/" + fund + "/2026-01-01";
        call(post(JANUARY + "/close"), payroll, null).andExpect(status().isOk());
        call(post(quarter + "/sent"), payroll, null).andExpect(status().isConflict());
        for (String month : List.of("2026-02-01", "2026-03-01")) {
            call(post(API + "/months/" + month + "/close"), payroll, null).andExpect(status().isOk());
        }
        call(post(quarter + "/sent"), payroll, null).andExpect(status().isOk());
        call(get(pension + "/reports?year=2026"), payroll, null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].label").value("1° trimestre 2026"))
                .andExpect(jsonPath("$[0].total").value(758.07))
                .andExpect(jsonPath("$[0].sentTotal").value(758.07))
                .andExpect(jsonPath("$[0].dueOn").value("2026-04-20"));
        String file = call(get(quarter + "/file?format=CSV"), payroll, null)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(file).contains("Ada Prova", "758,07");
        call(delete(quarter + "/sent"), payroll, null)
                .andExpect(jsonPath("$.sentOn").value((Object) null));
        assertThat(text(API + "/months/2026-03-01/slips/" + ada + "/pdf", payroll))
                .contains("Previdenza complementare", "TFR al fondo");
    }

    // --- supporto ------------------------------------------------------------------------------

    private static PayrollSettingsDto settings(@Nullable String name, @Nullable String taxCode) {
        return new PayrollSettingsDto(
                LocalDate.of(2026, 1, 1), name, taxCode, "Via Prova 1, Milano", "INPS-1", "INAIL-1", "AUT-1");
    }

    private ContractRequest contract(String basePay) {
        return new ContractRequest(
                LocalDate.of(2026, 1, 1),
                null,
                agreement.id(),
                agreement.minimums().getFirst().level(),
                null,
                new BigDecimal(basePay),
                null,
                null,
                null,
                null);
    }

    private UUID hire(String name, @Nullable UUID user, String basePay) {
        UUID id = employees
                .create(new EmployeeRequest(
                        EmployeeKind.EMPLOYEE,
                        name,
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
        pay.addContract(id, contract(basePay));
        return id;
    }

    private String text(String url, RequestPostProcessor token) throws Exception {
        byte[] pdf = call(get(url), token, null)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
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
