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

import it.orbita.consulting.dto.ClientContactDto;
import it.orbita.consulting.dto.ClientRequest;
import it.orbita.consulting.dto.OfferAnswerRequest;
import it.orbita.consulting.dto.OfferLineRequest;
import it.orbita.consulting.dto.OfferOutcomeRequest;
import it.orbita.consulting.dto.OfferRequest;
import it.orbita.consulting.dto.ProjectLineRequest;
import it.orbita.consulting.dto.ProjectRequest;
import it.orbita.consulting.model.WorkUnit;
import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.dto.UpdateModulesRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;
import it.orbita.workforce.dto.EmployeeRequest;
import it.orbita.workforce.model.EmployeeKind;
import it.orbita.workforce.service.EmployeeService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Aziende clienti, offerte con risposta dal link e commesse, attraverso le API. Oggi e' il 1 febbraio 2027. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConsultingIntegrationTest {

    private static final String API = "/api/v1/consulting";
    private static final String LINK = "/api/public/offers/{token}";
    private static final LocalDate MONTH_END = LocalDate.of(2027, 2, 28);

    /** Fermo: la scadenza delle offerte dipende dal giorno. */
    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-02-01T09:00:00Z"), ZoneOffset.UTC);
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
    JdbcTemplate jdbc;

    private UUID company;
    private RequestPostProcessor lead;
    private UUID ada;

    @BeforeEach
    void createCompany() {
        company = createTenant();
        lead = TestTokens.staffOf(company, "CONSULTING_MANAGE");
        ada = TenantContext.callAs(company, () -> {
            users.addMember(new CreateUserRequest(
                    "capo-" + company + "@example.com", "Capo", "Password-molto-lunga-1", Set.of(SystemRole.ADMIN)));
            return employees
                    .create(new EmployeeRequest(
                            EmployeeKind.EMPLOYEE,
                            "Ada",
                            "Rossi",
                            null,
                            null,
                            null,
                            null,
                            "Analista",
                            null,
                            null,
                            null,
                            null,
                            true))
                    .id();
        });
    }

    @Test
    void theClientAcceptsFromTheLinkAndTheProjectIsBorn() throws Exception {
        JsonNode offer = createOffer(MONTH_END);
        String token = offer.at("/token").asString();
        assertThat(offer.at("/total").decimalValue()).isEqualByComparingTo("9250.00");
        mvc.perform(get(LINK, token)).andExpect(status().isNotFound());

        call(post(API + "/offers/{id}/send", id(offer)), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SENT"));
        assertThat(recipients(offer)).containsExactly("bruna@acme.example");

        mvc.perform(get(LINK, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientName").value("Acme"))
                .andExpect(jsonPath("$.lines[0].employeeName").value("Ada Rossi"))
                .andExpect(jsonPath("$.payment").value("30 giorni fine mese"))
                .andExpect(jsonPath("$.internalNote").doesNotExist());

        answer(token, new OfferAnswerRequest(1, true, "Bruna Neri", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        answer(token, new OfferAnswerRequest(1, false, "Bruna Neri", null)).andExpect(status().isConflict());
        assertThat(recipients(offer)).contains("capo-" + company + "@example.com");

        call(get(API + "/projects"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].offerId").value(id(offer).toString()))
                .andExpect(jsonPath("$[0].lines.length()").value(2))
                .andExpect(jsonPath("$[0].lines[0].employeeName").value("Ada Rossi"))
                .andExpect(jsonPath("$[0].total").value(9250.00));
    }

    @Test
    void anAnswerToAnOldVersionIsRefused() throws Exception {
        JsonNode offer = createOffer(MONTH_END);
        String token = offer.at("/token").asString();
        call(post(API + "/offers/{id}/send", id(offer)), null).andExpect(status().isOk());

        call(put(API + "/offers/{id}", id(offer)), offerRequest(clientOf(offer), MONTH_END))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));
        mvc.perform(get(LINK, token)).andExpect(status().isNotFound());
        call(post(API + "/offers/{id}/send", id(offer)), null).andExpect(status().isOk());

        answer(token, new OfferAnswerRequest(1, true, "Bruna Neri", null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONSULTING_OFFER_CHANGED"));
        answer(token, new OfferAnswerRequest(2, false, "Bruna Neri", "Budget finito"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"));
        call(get(API + "/projects"), null).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void anExpiredOfferIsReadableButNotAcceptable() throws Exception {
        JsonNode offer = createOffer(LocalDate.of(2027, 1, 31));
        call(post(API + "/offers/{id}/send", id(offer)), null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CONSULTING_OFFER_EXPIRED"));

        // Mandata quando era valida, aperta il giorno dopo la scadenza.
        jdbc.update("update consulting_offer set status = 'SENT' where id = ?", id(offer));
        String token = offer.at("/token").asString();
        mvc.perform(get(LINK, token)).andExpect(jsonPath("$.expired").value(true));
        answer(token, new OfferAnswerRequest(1, true, "Bruna Neri", null))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CONSULTING_OFFER_EXPIRED"));

        // Un si' avuto al telefono si registra lo stesso.
        call(post(API + "/offers/{id}/outcome", id(offer)), new OfferOutcomeRequest(true, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").isNotEmpty());
    }

    @Test
    void thePdfShowsWhatTheClientReads() throws Exception {
        JsonNode offer = createOffer(MONTH_END);
        byte[] pdf = call(get(API + "/offers/{id}/pdf", id(offer)), null)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(new PDFTextStripper().getText(document))
                    .contains("Offerta n. " + offer.at("/number").asString())
                    .contains("Ada Rossi, Analisi funzionale", "20 giornate", "9.250,00", "a corpo")
                    .contains("30 giorni fine mese", "28/02/2027")
                    .doesNotContain("Margine");
        }
    }

    @Test
    void projectLinesKeepTheirIdAndAClosedProjectIsLocked() throws Exception {
        UUID client = createClient();
        JsonNode project = read(call(
                        post(API + "/projects"),
                        project(client, line(null, "Analisi", "20"), line(null, "Sviluppo", "40")))
                .andExpect(status().isCreated()));
        UUID kept = UUID.fromString(project.at("/lines/1/id").asString());

        call(
                        put(API + "/projects/{id}", id(project)),
                        project(client, line(kept, "Sviluppo", "50"), line(null, "Collaudo", "5")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines.length()").value(2))
                .andExpect(jsonPath("$.lines[0].id").value(kept.toString()))
                .andExpect(jsonPath("$.lines[0].budget").value(50));
        call(put(API + "/projects/{id}", id(project)), project(client, line(UUID.randomUUID(), "Altro", "1")))
                .andExpect(status().isUnprocessableContent());

        call(post(API + "/projects/{id}/close", id(project)), null)
                .andExpect(jsonPath("$.status").value("CLOSED"));
        call(put(API + "/projects/{id}", id(project)), project(client)).andExpect(status().isConflict());
    }

    @Test
    void aClientNeedsAValidAndUniqueVatNumber() throws Exception {
        createClient();
        call(post(API + "/clients"), client("Altra", "12345678903"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONSULTING_DUPLICATE_CLIENT"));
        call(post(API + "/clients"), client("Sbagliata", "12345678901"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CONSULTING_INVALID_CLIENT"));
    }

    @Test
    void anotherCompanyOrAnotherPermissionSeesNothing() throws Exception {
        JsonNode offer = createOffer(MONTH_END);
        RequestPostProcessor stranger = TestTokens.staffOf(createTenant(), "CONSULTING_MANAGE");
        mvc.perform(get(API + "/offers/{id}", id(offer)).with(stranger)).andExpect(status().isNotFound());
        mvc.perform(get(API + "/offers").with(stranger))
                .andExpect(jsonPath("$.length()").value(0));

        RequestPostProcessor hr = TestTokens.staffOf(company, "PERSONNEL_MANAGE", "SALARIES_MANAGE");
        mvc.perform(get(API + "/offers").with(hr)).andExpect(status().isForbidden());
        mvc.perform(get(API + "/offers")).andExpect(status().isBadRequest());
        mvc.perform(get(LINK, "inventato")).andExpect(status().isNotFound());

        tenants.suspend(company);
        jdbc.update("update consulting_offer set status = 'SENT' where id = ?", id(offer));
        mvc.perform(get(LINK, offer.at("/token").asString())).andExpect(status().isNotFound());
    }

    @Test
    void consultingBringsPersonnelWithIt() {
        assertThat(tenants.updateModules(company, new UpdateModulesRequest(Set.of(ModuleCode.CONSULTING)))
                        .modules())
                .containsExactlyInAnyOrder(ModuleCode.CONSULTING, ModuleCode.PERSONNEL);
    }

    // --- supporto ------------------------------------------------------------------------------

    private UUID createTenant() {
        return tenants.create(new CreateTenantRequest("Consulenza " + UUID.randomUUID(), Sector.CONSULTING, Set.of()))
                .id();
    }

    private UUID createClient() throws Exception {
        return id(
                read(call(post(API + "/clients"), client("Acme", "12345678903")).andExpect(status().isCreated())));
    }

    private static ClientRequest client(String name, String vatId) {
        return new ClientRequest(
                name,
                vatId,
                null,
                null,
                null,
                "Via Roma 1",
                "20100",
                "Milano",
                "mi",
                "IT",
                30,
                true,
                null,
                null,
                true,
                List.of(new ClientContactDto("Bruna Neri", "Acquisti", "bruna@acme.example", null)));
    }

    private JsonNode createOffer(LocalDate validUntil) throws Exception {
        return read(call(post(API + "/offers"), offerRequest(createClient(), validUntil))
                .andExpect(status().isCreated()));
    }

    private OfferRequest offerRequest(UUID client, LocalDate validUntil) {
        return new OfferRequest(
                client,
                null,
                "Bruna Neri",
                "bruna@acme.example",
                "Nuovo portale",
                LocalDate.of(2027, 3, 1),
                LocalDate.of(2027, 6, 30),
                validUntil,
                "Come d'accordo.",
                "Spese escluse.",
                "Margine da rivedere",
                List.of(
                        new OfferLineRequest(
                                ada, "Analisi funzionale", WorkUnit.DAY, new BigDecimal("400"), new BigDecimal("20")),
                        new OfferLineRequest(
                                null, "Collaudo", WorkUnit.FIXED, new BigDecimal("1250"), BigDecimal.ONE)));
    }

    private ProjectRequest project(UUID client, ProjectLineRequest... lines) {
        return new ProjectRequest(client, ada, "Portale", "PO-7", null, null, null, false, List.of(lines));
    }

    private ProjectLineRequest line(@Nullable UUID id, String description, String budget) {
        return new ProjectLineRequest(
                id, ada, description, WorkUnit.HOUR, new BigDecimal("50"), new BigDecimal(budget), null, null, null);
    }

    private ResultActions answer(String token, OfferAnswerRequest request) throws Exception {
        return mvc.perform(post(LINK + "/answer", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(request)));
    }

    private ResultActions call(MockHttpServletRequestBuilder request, @Nullable Object body) throws Exception {
        request.with(lead);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        return mvc.perform(request);
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static UUID id(JsonNode node) {
        return UUID.fromString(node.at("/id").asString());
    }

    private static UUID clientOf(JsonNode offer) {
        return UUID.fromString(offer.at("/clientId").asString());
    }

    private List<String> recipients(JsonNode offer) {
        return jdbc.queryForList(
                "select recipient_email from notification where reference_id = ?", String.class, id(offer));
    }
}
