package it.orbita.payroll;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.assertj.core.data.Offset;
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

import it.orbita.payroll.dto.BracketDto;
import it.orbita.payroll.dto.LocalDuesDto;
import it.orbita.payroll.dto.LocalTaxRequest;
import it.orbita.payroll.dto.PayEntryRequest;
import it.orbita.payroll.dto.PayProfileDto;
import it.orbita.payroll.dto.TaxRulesRequest;
import it.orbita.payroll.model.AgreementRule;
import it.orbita.payroll.model.LocalTaxKind;
import it.orbita.payroll.model.TaxRule;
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
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cedolini di prova attraverso le API. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PayrollIntegrationTest {

    private static final String API = "/api/v1/payroll";
    private static final String OCTOBER = API + "/months/2026-10-01";

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    TenantService tenants;

    @Autowired
    EmployeeService employees;

    @Autowired
    AgreementService agreements;

    @Autowired
    PayService pay;

    private UUID company;
    private UUID ada;
    private AgreementResponse agreement;
    private RequestPostProcessor payroll;

    @BeforeEach
    void createCompany() {
        company = tenants.create(new CreateTenantRequest("Paghe " + UUID.randomUUID(), Sector.CONSULTING, Set.of()))
                .id();
        payroll = TestTokens.staffOf(company, "PAYROLL_MANAGE");
        TenantContext.runAs(company, () -> {
            agreement = agreements.create(agreements.templates().getFirst().agreement());
            ada = hire("Ada", LocalDate.of(2026, 1, 1), null, "2500");
        });
    }

    @Test
    void aMonthIsPaidFromContractToNet() throws Exception {
        call(get(OCTOBER), TestTokens.staffOf(company, "SALARIES_MANAGE"), null).andExpect(status().isForbidden());
        TenantContext.runAs(company, () -> hire("Bea", LocalDate.of(2026, 10, 15), null, "2500"));
        call(get(OCTOBER), payroll, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].totals.gross").value(2500.00))
                .andExpect(jsonPath("$[0].totals.contributions").value(229.75))
                .andExpect(jsonPath("$[0].warnings.length()").value(0))
                // Dal 15 ottobre: 15 giorni su 27 dal lunedi' al sabato.
                .andExpect(jsonPath("$[1].totals.gross").value(1388.89));

        byte[] pdf = call(get(OCTOBER + "/slips/{id}/pdf", ada), payroll, null)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        assertThat(new String(pdf, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
    }

    @Test
    void entriesAndLocalTaxesChangeTheNet() throws Exception {
        JsonNode items = read(call(get(API + "/items"), payroll, null).andExpect(status().isOk()));
        assertThat(items.size()).isGreaterThan(5);
        assertThat(read(call(get(API + "/items"), payroll, null)).size()).isEqualTo(items.size());
        UUID overtime = item(items, "Straordinario 25%");
        JsonNode slip = read(call(
                        post(OCTOBER + "/slips/{id}/entries", ada),
                        payroll,
                        new PayEntryRequest(overtime, null, new BigDecimal("10"), null))
                .andExpect(status().isOk())
                // 2.500 / 173 x 125% x 10.
                .andExpect(jsonPath("$.totals.gross").value(2680.64))
                .andExpect(jsonPath("$.entries.length()").value(1)));
        call(
                        post(OCTOBER + "/slips/{id}/entries", ada),
                        payroll,
                        new PayEntryRequest(overtime, null, null, BigDecimal.TEN))
                .andExpect(status().is4xxClientError());
        call(
                        delete(
                                OCTOBER + "/slips/{id}/entries/{entry}",
                                ada,
                                slip.at("/entries/0/id").asString()),
                        payroll,
                        null)
                .andExpect(jsonPath("$.totals.gross").value(2500.00));

        double before = net("2026-10-01");
        PayProfileDto profile = new PayProfileDto(
                "Lombardia",
                "Milano",
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                true,
                new LocalDuesDto(new BigDecimal("100"), new BigDecimal("11"), new BigDecimal("9")));
        call(put(API + "/profiles/{id}/2026", ada), payroll, profile).andExpect(status().isOk());
        // Decima rata di 100/11 (9,10 per gli arrotondamenti), 1 e 1.
        assertThat(net("2026-10-01")).isCloseTo(before - 11.09, Offset.offset(0.011));
        call(put(API + "/profiles/{id}/2026", UUID.randomUUID()), payroll, profile)
                .andExpect(status().isNotFound());
    }

    @Test
    void rulesHaveADateAndCanBeCorrected() throws Exception {
        JsonNode initial = read(call(get(API + "/tax-rules"), payroll, null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value((Object) null)));
        assertThat(initial.at("/0/taxBrackets").size()).isEqualTo(3);
        call(get(API + "/months/2027-01-01"), payroll, null)
                .andExpect(jsonPath("$[0].warnings", hasItem(containsString("regole usate sono quelle del 2026"))));

        TaxRulesRequest next = new TaxRulesRequest(
                LocalDate.of(2027, 1, 1),
                Map.of(TaxRule.LOW_DEDUCTION, new BigDecimal("2000")),
                List.of(bracket("28000", "20"), bracket(null, "43")),
                List.of());
        call(post(API + "/tax-rules"), payroll, next).andExpect(status().isCreated());
        call(post(API + "/tax-rules"), payroll, next).andExpect(status().isConflict());
        // Le regole iniziali restano per il 2026.
        call(get(API + "/tax-rules"), payroll, null)
                .andExpect(jsonPath("$.length()").value(2));
        assertThat(net("2027-01-01")).isGreaterThan(net("2026-10-01"));
        call(
                        post(API + "/tax-rules"),
                        payroll,
                        new TaxRulesRequest(
                                LocalDate.of(2028, 1, 1), Map.of(), List.of(bracket("28000", "20")), List.of()))
                .andExpect(status().isUnprocessableContent());

        call(
                        put(API + "/agreement-rules/{id}", agreement.id()),
                        payroll,
                        Map.of("amounts", Map.of(AgreementRule.EMPLOYEE_PERCENT, "10")))
                .andExpect(status().isOk());
        call(get(OCTOBER), payroll, null)
                .andExpect(jsonPath("$[0].totals.contributions").value(250.00));

        LocalTaxRequest town = new LocalTaxRequest(
                LocalTaxKind.TOWN, "Milano", 2026, new BigDecimal("23000"), List.of(bracket(null, "0.8")));
        call(post(API + "/local-taxes"), payroll, town).andExpect(status().isCreated());
        call(post(API + "/local-taxes"), payroll, town).andExpect(status().isConflict());
    }

    // --- supporto ------------------------------------------------------------------------------

    private UUID hire(String name, LocalDate from, @Nullable LocalDate to, String basePay) {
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
                        null,
                        null,
                        true))
                .id();
        pay.addContract(
                id,
                new ContractRequest(
                        from,
                        to,
                        agreement.id(),
                        agreement.minimums().getFirst().level(),
                        null,
                        new BigDecimal(basePay),
                        null,
                        null,
                        null));
        return id;
    }

    private static BracketDto bracket(@Nullable String upTo, String percent) {
        return new BracketDto(upTo == null ? null : new BigDecimal(upTo), new BigDecimal(percent));
    }

    private static UUID item(JsonNode items, String name) {
        return items.valueStream()
                .filter(item -> item.get("name").asString().equals(name))
                .map(item -> UUID.fromString(item.get("id").asString()))
                .findFirst()
                .orElseThrow();
    }

    private double net(String month) throws Exception {
        return read(call(get(API + "/months/{month}/slips/{id}", month, ada), payroll, null)
                        .andExpect(status().isOk()))
                .at("/totals/net")
                .asDouble();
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
