package it.orbita.workforce;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;
import it.orbita.workforce.dto.AgreementRequest;
import it.orbita.workforce.dto.AgreementResponse;
import it.orbita.workforce.dto.ContractRequest;
import it.orbita.workforce.dto.EmployeeRequest;
import it.orbita.workforce.model.EmployeeKind;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Persone, contratti nazionali, stipendi e costo del lavoro, attraverso le API. Oggi e' il 1 febbraio 2027. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkforceIntegrationTest {

    private static final String API = "/api/v1/workforce";
    private static final LocalDate YEAR_START = LocalDate.of(2027, 1, 1);

    /** Fermo: gli avvisi e il contratto in corso dipendono dal giorno. */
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

    private UUID company;
    private RequestPostProcessor hr;

    @BeforeEach
    void createCompany() {
        TenantResponse tenant =
                tenants.create(new CreateTenantRequest("Consulenza " + UUID.randomUUID(), Sector.CONSULTING, Set.of()));
        assertThat(tenant.modules()).containsExactlyInAnyOrder(ModuleCode.PERSONNEL, ModuleCode.CONSULTING);
        company = tenant.id();
        hr = TestTokens.staffOf(company, "PERSONNEL_MANAGE", "SALARIES_MANAGE");
    }

    @Test
    void theCostOfAnEmployeeComesFromTheNationalAgreement() throws Exception {
        AgreementResponse metal = agreement("METALMECCANICA_INDUSTRIA");
        UUID ada = employee("Ada", EmployeeKind.EMPLOYEE, null, null);

        mvc.perform(post(API + "/employees/{id}/pay/contracts", ada)
                        .with(hr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(salary(YEAR_START, metal.id(), "C3", "2211.43", "100"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contracts[0].current").value(true))
                .andExpect(jsonPath("$.cost.annualGross").value(28748.59))
                .andExpect(jsonPath("$.cost.severance").value(2129.53))
                .andExpect(jsonPath("$.cost.annualCost").value(39502.70))
                .andExpect(jsonPath("$.cost.workableHours").value(1736.0))
                .andExpect(jsonPath("$.cost.hourlyCost").value(22.76));
    }

    @Test
    void partTimeHalvesPayAndHoursButNotTheHourlyCost() throws Exception {
        AgreementResponse retail = agreement("COMMERCIO_CONFCOMMERCIO");
        UUID ada = employee("Ada", EmployeeKind.EMPLOYEE, null, null);

        mvc.perform(post(API + "/employees/{id}/pay/contracts", ada)
                        .with(hr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(salary(YEAR_START, retail.id(), "III", "2024.38", "50"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cost.monthlyGross").value(1012.19))
                .andExpect(jsonPath("$.cost.workableHours").value(861.5))
                .andExpect(jsonPath("$.cost.hourlyCost").value(22.60));
    }

    @Test
    void aRaiseClosesTheOpenContractAndKeepsTheHistory() throws Exception {
        AgreementResponse metal = agreement("METALMECCANICA_INDUSTRIA");
        UUID ada = employee("Ada", EmployeeKind.EMPLOYEE, null, null);
        addContract(ada, salary(YEAR_START, metal.id(), "C3", "2211.43", "100"));
        JsonNode sheet = addContract(ada, salary(LocalDate.of(2027, 3, 1), metal.id(), "B1", "2600", "100"));

        assertThat(sheet.at("/contracts/0/startsOn").asString()).isEqualTo("2027-03-01");
        assertThat(sheet.at("/contracts/0/current").asBoolean()).isFalse();
        assertThat(sheet.at("/contracts/1/endsOn").asString()).isEqualTo("2027-02-28");
        assertThat(sheet.at("/contracts/1/current").asBoolean()).isTrue();

        mvc.perform(post(API + "/employees/{id}/pay/contracts", ada)
                        .with(hr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(salary(YEAR_START, metal.id(), "C3", "2211.43", "100"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WORKFORCE_CONTRACT_OVERLAP"));
    }

    @Test
    void alertsWhoIsBelowTheMinimumTodayOrAtTheNextIncrease() throws Exception {
        AgreementResponse metal = agreement("METALMECCANICA_INDUSTRIA");
        AgreementResponse retail = agreement("COMMERCIO_CONFCOMMERCIO");
        // Dal 1 febbraio 2027 il III livello del commercio sale a 2.070,63.
        addContract(
                employee("Bice", EmployeeKind.EMPLOYEE, null, null),
                salary(YEAR_START, retail.id(), "III", "2024.38", "100"));
        addContract(
                employee("Carlo", EmployeeKind.EMPLOYEE, null, null),
                salary(YEAR_START, metal.id(), "C3", "2211.43", "100"));
        addContract(
                employee("Dora", EmployeeKind.EMPLOYEE, null, null),
                salary(YEAR_START, metal.id(), "C3", "3000", "100"));

        mvc.perform(get(API + "/pay/alerts").with(hr))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].employeeName").value("Bice Rossi"))
                .andExpect(jsonPath("$[0].upcoming").value(false))
                .andExpect(jsonPath("$[0].minimum").value(2070.63))
                .andExpect(jsonPath("$[1].employeeName").value("Carlo Rossi"))
                .andExpect(jsonPath("$[1].upcoming").value(true))
                .andExpect(jsonPath("$[1].from").value("2027-06-01"));
    }

    @Test
    void anExternalHasADailyRateAndNoSalary() throws Exception {
        UUID eva = employee("Eva", EmployeeKind.EXTERNAL, null, null);
        JsonNode sheet = addContract(
                eva,
                new ContractRequest(YEAR_START, null, null, null, null, null, null, null, new BigDecimal("280"), null));
        assertThat(sheet.at("/cost/hourlyCost").decimalValue()).isEqualByComparingTo("35");
        assertThat(sheet.at("/cost/annualCost").isNull()).isTrue();

        mvc.perform(put(API + "/employees/{id}", eva)
                        .with(hr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(person("Eva", EmployeeKind.EMPLOYEE, null, null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WORKFORCE_KIND_LOCKED"));
    }

    @Test
    void salariesNeedTheirOwnPermission() throws Exception {
        UUID ada = employee("Ada", EmployeeKind.EMPLOYEE, null, null);
        RequestPostProcessor office = TestTokens.staffOf(company, "PERSONNEL_MANAGE");
        mvc.perform(get(API + "/employees").with(office)).andExpect(status().isOk());
        mvc.perform(get(API + "/employees/{id}/pay", ada).with(office)).andExpect(status().isForbidden());
        mvc.perform(get(API + "/pay/alerts").with(office)).andExpect(status().isForbidden());
        mvc.perform(get(API + "/agreements").with(office)).andExpect(status().isForbidden());
    }

    @Test
    void anotherCompanySeesNothing() throws Exception {
        UUID ada = employee("Ada", EmployeeKind.EMPLOYEE, null, null);
        UUID other = tenants.create(new CreateTenantRequest("Altra " + UUID.randomUUID(), Sector.CONSULTING, Set.of()))
                .id();
        RequestPostProcessor stranger = TestTokens.staffOf(other, "PERSONNEL_MANAGE", "SALARIES_MANAGE");
        mvc.perform(get(API + "/employees").with(stranger))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get(API + "/employees/{id}/pay", ada).with(stranger)).andExpect(status().isNotFound());
    }

    @Test
    void nobodyIsTheirOwnManager() throws Exception {
        UUID boss = employee("Anna", EmployeeKind.EMPLOYEE, null, null);
        UUID ada = employee("Ada", EmployeeKind.EMPLOYEE, boss, null);
        mvc.perform(put(API + "/employees/{id}", boss)
                        .with(hr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(person("Anna", EmployeeKind.EMPLOYEE, ada, null))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("WORKFORCE_INVALID_MANAGER"));
    }

    @Test
    void aRemovedUserLeavesTheRecordWithoutAccount() throws Exception {
        UUID user = TenantContext.callAs(
                company,
                () -> users.addMember(new CreateUserRequest(
                                UUID.randomUUID() + "@example.com",
                                "Ada",
                                "Password-lunga-2027",
                                Set.of(SystemRole.MANAGER)))
                        .userId());
        employee("Ada", EmployeeKind.EMPLOYEE, null, user);
        TenantContext.runAs(company, () -> users.removeMember(user));

        mvc.perform(get(API + "/employees").with(hr))
                .andExpect(jsonPath("$[0].firstName").value("Ada"))
                .andExpect(jsonPath("$[0].userId").isEmpty());
    }

    @Test
    void theCompanyChangesRulesButNotUnderAContractInUse() throws Exception {
        AgreementResponse metal = agreement("METALMECCANICA_INDUSTRIA");
        addContract(
                employee("Ada", EmployeeKind.EMPLOYEE, null, null),
                salary(YEAR_START, metal.id(), "C3", "2211.43", "100"));
        AgreementRequest onlyA1 = new AgreementRequest(
                metal.name(),
                metal.monthsPerYear(),
                metal.hourlyDivisor(),
                metal.weeklyHours(),
                metal.leaveHours(),
                metal.permitHours(),
                null,
                null,
                metal.minimums().stream().filter(m -> m.level().equals("A1")).toList(),
                null);
        mvc.perform(put(API + "/agreements/{id}", metal.id())
                        .with(hr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(onlyA1)))
                .andExpect(status().isConflict());
        mvc.perform(delete(API + "/agreements/{id}", metal.id()).with(hr)).andExpect(status().isConflict());

        // Il rifiuto non lascia modifiche a meta'.
        mvc.perform(get(API + "/agreements").with(hr))
                .andExpect(jsonPath("$[0].minimums.length()").value(27));
    }

    private AgreementResponse agreement(String code) throws Exception {
        JsonNode templates = read(mvc.perform(get(API + "/agreements/templates").with(hr))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
        for (JsonNode template : templates) {
            if (template.at("/code").asString().equals(code)) {
                String created = mvc.perform(post(API + "/agreements")
                                .with(hr)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(template.at("/agreement").toString()))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
                return json.readValue(created, AgreementResponse.class);
            }
        }
        throw new AssertionError("Modello mancante: " + code + " tra " + List.of(templates));
    }

    private UUID employee(String name, EmployeeKind kind, UUID manager, UUID user) throws Exception {
        String body = mvc.perform(post(API + "/employees")
                        .with(hr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(person(name, kind, manager, user))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(read(body).at("/id").asString());
    }

    private JsonNode addContract(UUID employee, ContractRequest request) throws Exception {
        return read(mvc.perform(post(API + "/employees/{id}/pay/contracts", employee)
                        .with(hr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private JsonNode read(String body) {
        return json.readTree(body);
    }

    private static EmployeeRequest person(String name, EmployeeKind kind, UUID manager, UUID user) {
        return new EmployeeRequest(
                kind, name, "Rossi", null, null, null, null, "Analista", null, manager, user, null, true);
    }

    private static ContractRequest salary(
            LocalDate from, UUID agreement, String level, String basePay, String partTime) {
        return new ContractRequest(
                from,
                null,
                agreement,
                level,
                new BigDecimal(partTime),
                new BigDecimal(basePay),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                null,
                null);
    }
}
