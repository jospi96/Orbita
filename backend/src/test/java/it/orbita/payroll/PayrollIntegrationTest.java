package it.orbita.payroll;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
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
import it.orbita.payroll.dto.YearOpeningDto;
import it.orbita.payroll.model.AgreementRule;
import it.orbita.payroll.model.LocalTaxKind;
import it.orbita.payroll.model.TaxRule;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;
import it.orbita.workforce.dao.LeaveRepository;
import it.orbita.workforce.dto.AgreementResponse;
import it.orbita.workforce.dto.ContractRequest;
import it.orbita.workforce.dto.EmployeeRequest;
import it.orbita.workforce.entity.Leave;
import it.orbita.workforce.model.EmployeeKind;
import it.orbita.workforce.model.LeaveType;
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

    @Autowired
    LeaveRepository absences;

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
                false,
                new LocalDuesDto(new BigDecimal("100"), new BigDecimal("11"), new BigDecimal("9")),
                opening("0"),
                null);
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

    @Test
    void theYearClosesInDecemberWithTheThirteenth() throws Exception {
        LocalTaxRequest region = new LocalTaxRequest(
                LocalTaxKind.REGION, "Lombardia", 2026, BigDecimal.ZERO, List.of(bracket(null, "1")));
        call(post(API + "/local-taxes"), payroll, region).andExpect(status().isCreated());
        PayProfileDto profile = new PayProfileDto(
                "Lombardia", null, BigDecimal.ZERO, BigDecimal.ZERO, true, false, zeroDues(), opening("1000"), null);
        call(put(API + "/profiles/{id}/2026", ada), payroll, profile).andExpect(status().isOk());
        String december = API + "/months/2026-12-01";
        call(get(december), payroll, null)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].kind").value("THIRTEENTH"))
                .andExpect(jsonPath("$[1].totals.gross").value(2500.00));
        call(get(december + "/slips/{id}", ada), payroll, null)
                // 13 mensilita' da 2.500 meno il 9,19%, all'1%.
                .andExpect(jsonPath("$.nextDues.region").value(295.13))
                // 1.000 con l'1,5% meno il 17%, piu' il TFR di 13 mensilita'.
                .andExpect(jsonPath("$.severanceFund").value(3257.42))
                .andExpect(jsonPath("$.warnings", hasItem(containsString("addizionali 2026"))));
        call(get(december + "/slips/{id}/pdf?kind=THIRTEENTH", ada), payroll, null)
                .andExpect(status().isOk());
    }

    @Test
    void whoLeavesGetsEverythingLeft() throws Exception {
        TenantContext.runAs(company, () -> hire("Bea", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30), "2500"));
        JsonNode month = read(call(get(API + "/months/2026-06-01"), payroll, null));
        String bea = month.at("/1/employeeId").asString();
        JsonNode slip = read(call(get(API + "/months/2026-06-01/slips/{id}", bea), payroll, null));
        assertThat(line(slip, "Ratei tredicesima, mesi")).isEqualTo(1250.00);
        assertThat(line(slip, "Ferie e permessi non goduti, ore")).isPositive();
        assertThat(line(slip, "TFR")).isPositive();
        assertThat(line(slip, "Imposta sul TFR")).isNegative();
        assertThat(line(slip, "Conguaglio IRPEF dell'anno")).isNotZero();
        call(get(API + "/months/2026-07-01"), payroll, null)
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void sicknessAndMaternityArePaidByInpsAndCompany() throws Exception {
        // Lunedi' 5 ottobre - mercoledi' 14: otto giorni di lavoro, i primi tre a carico dell'azienda.
        TenantContext.runAs(company, () -> {
            leave(LeaveType.SICKNESS, LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 14));
            leave(LeaveType.MATERNITY, LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 30));
        });
        call(
                        put(API + "/agreement-rules/{id}", agreement.id()),
                        payroll,
                        Map.of("amounts", Map.of(AgreementRule.SICK_INPS, "1", AgreementRule.SICK_EARLY_PERCENT, "75")))
                .andExpect(status().isOk());
        JsonNode sick = read(call(get(OCTOBER + "/slips/{id}", ada), payroll, null));
        double hourly = 2500.0 / 173;
        assertThat(line(sick, "Malattia, ore tolte dalla paga")).isCloseTo(-64 * hourly, Offset.offset(0.01));
        // Dal quarto giorno il 50%: cinque giorni di lavoro, da giovedi' 8.
        assertThat(line(sick, "Malattia, indennità INPS")).isCloseTo(40 * hourly / 2, Offset.offset(0.01));
        assertThat(line(sick, "Malattia, a carico dell'azienda"))
                .isCloseTo(24 * hourly + 40 * hourly * (0.75 - 0.5 / 0.9081), Offset.offset(0.02));
        assertThat(net("2026-10-01")).isLessThan(net("2026-09-01"));
        // La maternita' integrata al 100% lascia quasi lo stesso netto, mai di piu'.
        assertThat(net("2026-11-01")).isCloseTo(net("2026-09-01"), Offset.offset(5.0));
    }

    @Test
    void theSlipShowsLeaveSeniorityAndYearTotals() throws Exception {
        UUID cleo = TenantContext.callAs(company, () -> {
            leave(LeaveType.VACATION, LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 9));
            // Assenza di novembre: a fine ottobre non e' ancora goduta.
            leave(LeaveType.VACATION, LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 6));
            return hire("Cleo", LocalDate.of(2026, 1, 1), null, "2500", LocalDate.of(2024, 5, 15));
        });
        call(get(OCTOBER + "/slips/{id}", ada), payroll, null)
                .andExpect(jsonPath("$.warnings.length()").value(0))
                .andExpect(jsonPath("$.details.vacation.previous").value(0.0))
                .andExpect(jsonPath("$.details.vacation.accrued").value(133.33))
                .andExpect(jsonPath("$.details.vacation.taken").value(40.0))
                .andExpect(jsonPath("$.details.vacation.left").value(93.33))
                .andExpect(jsonPath("$.details.permits.left").value(86.67))
                .andExpect(jsonPath("$.details.seniority.steps").value(0))
                .andExpect(jsonPath("$.details.seniority.nextOn").value("2028-01-01"))
                .andExpect(jsonPath("$.details.year.contributionBase").value(25000));
        call(get(OCTOBER + "/slips/{id}", cleo), payroll, null)
                .andExpect(jsonPath("$.details.seniority.steps").value(1))
                .andExpect(jsonPath("$.details.seniority.stepAmount").value(21.59))
                .andExpect(jsonPath("$.details.seniority.nextOn").value("2028-06-01"))
                // Lo scatto e' maturato ma nel contratto non c'e'.
                .andExpect(jsonPath("$.warnings.length()").value(1));

        String text = text(call(get(OCTOBER + "/slips/{id}/pdf", cleo), payroll, null)
                .andReturn()
                .getResponse()
                .getContentAsByteArray());
        assertThat(text).contains("Prossimo scatto", "01/06/2028", "1 di 5", "Residuo anni prec.", "133,33");
    }

    // --- supporto ------------------------------------------------------------------------------

    private static String text(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private UUID hire(String name, LocalDate from, @Nullable LocalDate to, String basePay) {
        return hire(name, from, to, basePay, null);
    }

    private UUID hire(
            String name, LocalDate from, @Nullable LocalDate to, String basePay, @Nullable LocalDate seniorityFrom) {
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
                        null,
                        seniorityFrom));
        return id;
    }

    private void leave(LeaveType type, LocalDate from, LocalDate to) {
        Leave leave = new Leave(ada, new Leave.Details(type, from, to, null, null, null));
        leave.approve("Prova", Instant.now());
        absences.save(leave);
    }

    private static double line(JsonNode slip, String label) {
        return slip.get("lines")
                .valueStream()
                .filter(line -> line.get("label").asString().equals(label))
                .mapToDouble(line -> line.get("amount").asDouble())
                .sum();
    }

    private static LocalDuesDto zeroDues() {
        return new LocalDuesDto(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    private static YearOpeningDto opening(String fund) {
        return new YearOpeningDto(
                1,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                0,
                BigDecimal.ZERO,
                new BigDecimal(fund),
                BigDecimal.ZERO);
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
