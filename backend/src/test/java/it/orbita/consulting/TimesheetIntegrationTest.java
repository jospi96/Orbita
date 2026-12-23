package it.orbita.consulting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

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

import it.orbita.consulting.dto.ActivityDto;
import it.orbita.consulting.dto.ClientRequest;
import it.orbita.consulting.dto.ProjectLineRequest;
import it.orbita.consulting.dto.ProjectRequest;
import it.orbita.consulting.dto.TimeEntryDto;
import it.orbita.consulting.dto.TimesheetRequest;
import it.orbita.consulting.model.WorkUnit;
import it.orbita.consulting.service.ClientCompanyService;
import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.Permission;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;
import it.orbita.workforce.dto.AbsenceRequest;
import it.orbita.workforce.dto.ContractRequest;
import it.orbita.workforce.dto.DecisionRequest;
import it.orbita.workforce.dto.EmployeeRequest;
import it.orbita.workforce.dto.LeaveAccountRequest;
import it.orbita.workforce.dto.WorkCalendarDto;
import it.orbita.workforce.model.EmployeeKind;
import it.orbita.workforce.model.LeaveType;
import it.orbita.workforce.service.AgreementService;
import it.orbita.workforce.service.EmployeeService;
import it.orbita.workforce.service.PayService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ore, assenze e approvazioni attraverso le API. Ada (metalmeccanica) e Bea dipendono da Lea, che non ha
 * responsabile; Carlo non dipende da nessuno. Oggi e' il 10 marzo 2027.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TimesheetIntegrationTest {

    private static final String CONSULTING = "/api/v1/consulting";
    private static final String WORKFORCE = "/api/v1/workforce";
    private static final String MARCH = CONSULTING + "/my-timesheets/2027-03-01";
    private static final LocalDate MONDAY = LocalDate.of(2027, 3, 1);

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
    AgreementService agreements;

    @Autowired
    PayService pay;

    @Autowired
    ClientCompanyService clients;

    @Autowired
    JdbcTemplate jdbc;

    private UUID company;
    private UUID client;
    private Person lea;
    private Person ada;
    private Person bea;
    private Person carlo;
    private RequestPostProcessor manager;

    private record Person(UUID id, RequestPostProcessor token) {}

    @BeforeEach
    void createCompany() {
        company = tenants.create(new CreateTenantRequest("Ore " + UUID.randomUUID(), Sector.CONSULTING, Set.of()))
                .id();
        manager = TestTokens.staffOf(company, "PERSONNEL_MANAGE", "CONSULTING_MANAGE");
        TenantContext.runAs(company, () -> {
            lea = person("Lea", SystemRole.PROJECT_LEAD, null);
            ada = person("Ada", SystemRole.CONSULTANT, lea.id());
            bea = person("Bea", SystemRole.CONSULTANT, lea.id());
            carlo = person("Carlo", SystemRole.CONSULTANT, null);
            UUID metal = agreements
                    .create(agreements.templates().stream()
                            .filter(template -> template.code().equals("METALMECCANICA_INDUSTRIA"))
                            .findFirst()
                            .orElseThrow()
                            .agreement())
                    .id();
            pay.addContract(
                    ada.id(),
                    new ContractRequest(
                            LocalDate.of(2027, 1, 1),
                            null,
                            metal,
                            "C3",
                            new BigDecimal(100),
                            new BigDecimal("2500"),
                            null,
                            null,
                            null,
                            null));
            client = clients.create(new ClientRequest(
                            "Acme", null, null, null, null, null, null, null, null, "IT", 30, true, null, null, true,
                            List.of()))
                    .id();
        });
    }

    @Test
    void hoursGoFromTheConsultantToTheBudget() throws Exception {
        JsonNode project = createProject(lea.token(), line(null, ada.id(), "10"));
        UUID work = UUID.fromString(project.at("/lines/0/id").asString());
        assertThat(project.at("/managerId").asString()).isEqualTo(lea.id().toString());

        call(get(MARCH), ada.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.works[0].id").value(work.toString()))
                .andExpect(jsonPath("$.works[0].rate").doesNotExist())
                .andExpect(jsonPath("$.days.length()").value(31))
                // 23 giorni feriali meno la Pasquetta del 29.
                .andExpect(jsonPath("$.days[28].holiday").value("Pasquetta"))
                .andExpect(jsonPath("$.expectedHours").value(176.0));

        TimesheetRequest eightDays = hours(work, 8, "8");
        call(put(MARCH), ada.token(), eightDays).andExpect(status().isOk());
        // Salvare di nuovo le stesse ore, piu' poche o diverse non crea doppioni.
        call(put(MARCH), ada.token(), hours(work, 5, "7.5"))
                .andExpect(jsonPath("$.totalHours").value(37.5));
        call(put(MARCH), ada.token(), eightDays)
                .andExpect(jsonPath("$.entries.length()").value(8))
                .andExpect(jsonPath("$.totalHours").value(64.0));
        budgetUsed("0");

        UUID sheet = id(read(call(post(MARCH + "/submit"), ada.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))));
        call(put(MARCH), ada.token(), eightDays).andExpect(status().isConflict());
        assertThat(mails(ada.id())).containsExactly("lea@" + company + ".example");
        // 8 giornate su 10: arrivati all'80% la commessa si segnala.
        budgetUsed("8.00").andExpect(jsonPath("$[0].budgetAlert").value(true));

        call(post(CONSULTING + "/team-timesheets/{id}/decision", sheet), lea.token(), new DecisionRequest(true, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        call(post(MARCH + "/withdraw"), ada.token(), null).andExpect(status().isConflict());

        // Ore approvate da correggere: tornano al consulente e non contano piu' nel budget.
        call(
                        post(CONSULTING + "/team-timesheets/{id}/decision", sheet),
                        lea.token(),
                        new DecisionRequest(false, "Manca il 3"))
                .andExpect(jsonPath("$.status").value("REJECTED"));
        budgetUsed("0");
        call(put(MARCH), ada.token(), hours(work, 2, "8")).andExpect(status().isOk());

        // La riga ha delle ore: non sparisce e non cambia persona.
        call(put(CONSULTING + "/projects/{id}", id(project)), lea.token(), project(line(work, bea.id(), "10")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONSULTING_PROJECT_LINE_USED"));
        call(put(CONSULTING + "/projects/{id}", id(project)), lea.token(), project(line(work, ada.id(), "20")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].budget").value(20));
    }

    @Test
    void hoursAreCheckedAgainstTheAssignment() throws Exception {
        JsonNode project = createProject(manager, line(null, ada.id(), "10"), line(null, bea.id(), "10"));
        UUID adas = UUID.fromString(project.at("/lines/0/id").asString());
        UUID beas = UUID.fromString(project.at("/lines/1/id").asString());

        refused(entry(MONDAY, beas, "8"));
        refused(entry(MONDAY, adas, "7.25"));
        refused(entry(MONDAY.minusDays(1), adas, "8"));
        refused(entry(MONDAY, adas, "4"), entry(MONDAY, adas, "4"));
        UUID training = UUID.fromString(
                read(call(put(CONSULTING + "/activities"), manager, List.of(new ActivityDto(null, "Formazione", true)))
                                .andExpect(status().isOk()))
                        .at("/0/id")
                        .asString());
        refused(entry(MONDAY, adas, "20"), entry(MONDAY, training, "5"));
        call(put(MARCH), ada.token(), new TimesheetRequest(List.of(entry(MONDAY, training, "8"))))
                .andExpect(status().isOk());

        // Commessa chiusa: niente ore nuove. Lo stesso per un'attivita' tolta, ma le ore scritte restano.
        call(post(CONSULTING + "/projects/{id}/close", id(project)), manager, null)
                .andExpect(status().isOk());
        refused(entry(MONDAY, adas, "8"));
        call(
                        put(CONSULTING + "/activities"),
                        manager,
                        List.of(
                                new ActivityDto(training, "Formazione", false),
                                new ActivityDto(null, "Riunioni", true)))
                .andExpect(jsonPath("$.length()").value(2));
        call(put(MARCH), ada.token(), new TimesheetRequest(List.of(entry(MONDAY, training, "8"))))
                .andExpect(status().isOk());
        refused(entry(MONDAY, training, "7"));
        call(put(CONSULTING + "/activities"), manager, List.of(new ActivityDto(null, "RIUNIONI", true)))
                .andExpect(status().isConflict());

        call(post(CONSULTING + "/my-timesheets/2027-04-01/submit"), ada.token(), null)
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void leaveIsRequestedApprovedAndScaledFromTheBalance() throws Exception {
        // Due mesi maturati su dodici: 160 ore di ferie e 104 di permessi all'anno.
        call(get(WORKFORCE + "/my-absences"), ada.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyHours").value(8.0))
                .andExpect(jsonPath("$.vacation.available").value(26.67))
                .andExpect(jsonPath("$.permit.available").value(17.33))
                .andExpect(jsonPath("$.vacation.yearEnd").value(160.0));

        // Dal venerdi' al martedi' dopo Pasqua: contano solo venerdi' e martedi'.
        UUID easter = id(read(call(
                        post(WORKFORCE + "/my-absences"),
                        ada.token(),
                        absence(LeaveType.VACATION, "2027-03-26", "2027-03-30", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalHours").value(16.0))));
        call(post(WORKFORCE + "/my-absences"), ada.token(), absence(LeaveType.PERMIT, "2027-03-30", "2027-03-30", "2"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WORKFORCE_ABSENCE_OVERLAP"));
        call(
                        post(WORKFORCE + "/my-absences"),
                        ada.token(),
                        absence(LeaveType.VACATION, "2027-03-27", "2027-03-28", null))
                .andExpect(status().isUnprocessableContent());

        call(get(WORKFORCE + "/team-absences"), lea.token(), null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].employeeName").value("Ada Prova"))
                .andExpect(jsonPath("$[0].balance.pending").value(16.0));
        call(post(WORKFORCE + "/team-absences/{id}/decision", easter), lea.token(), new DecisionRequest(true, null))
                .andExpect(status().isOk());

        call(get(WORKFORCE + "/my-absences"), ada.token(), null)
                .andExpect(jsonPath("$.vacation.available").value(10.67))
                .andExpect(jsonPath("$.vacation.yearEnd").value(144.0));
        call(get(MARCH), ada.token(), null)
                .andExpect(jsonPath("$.expectedHours").value(160.0))
                .andExpect(jsonPath("$.days[25].absence").value("VACATION"));

        call(post(WORKFORCE + "/my-absences/{id}/withdraw", easter), ada.token(), null)
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        call(get(WORKFORCE + "/my-absences"), ada.token(), null)
                .andExpect(jsonPath("$.vacation.available").value(26.67));
    }

    @Test
    void sicknessNeedsNoApprovalAndKeepsNoDiagnosis() throws Exception {
        call(
                        post(WORKFORCE + "/my-absences"),
                        ada.token(),
                        new AbsenceRequest(
                                LeaveType.SICKNESS,
                                LocalDate.of(2027, 3, 10),
                                LocalDate.of(2027, 3, 12),
                                null,
                                "123456789",
                                "influenza"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.certificate").value("123456789"))
                .andExpect(jsonPath("$.note").doesNotExist());
        assertThat(jdbc.queryForList("select body from notification where reference_id = ?", String.class, ada.id()))
                .hasSize(1)
                .allSatisfy(body -> assertThat(body).doesNotContainIgnoringCase("malattia"));
    }

    @Test
    void whoLeadsSeesAndApprovesOnlyTheirGroup() throws Exception {
        createProject(manager, line(null, ada.id(), "10"));
        JsonNode other = createProject(manager, line(null, carlo.id(), "10"));
        call(get(CONSULTING + "/projects"), lea.token(), null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].lines[0].employeeName").value("Ada Prova"));
        call(post(CONSULTING + "/projects/{id}/close", id(other)), lea.token(), null)
                .andExpect(status().isNotFound());
        call(get(CONSULTING + "/projects"), manager, null)
                .andExpect(jsonPath("$.length()").value(2));
        call(put(CONSULTING + "/activities"), lea.token(), List.of()).andExpect(status().isForbidden());

        UUID carlos = id(read(call(
                        post(WORKFORCE + "/my-absences"),
                        carlo.token(),
                        absence(LeaveType.UNPAID, "2027-03-15", "2027-03-15", null))
                .andExpect(status().isCreated())));
        UUID leas = id(read(call(
                        post(WORKFORCE + "/my-absences"),
                        lea.token(),
                        absence(LeaveType.UNPAID, "2027-03-16", "2027-03-16", null))
                .andExpect(status().isCreated())));
        DecisionRequest yes = new DecisionRequest(true, null);
        call(post(WORKFORCE + "/team-absences/{id}/decision", carlos), lea.token(), yes)
                .andExpect(status().isNotFound());
        call(post(WORKFORCE + "/team-absences/{id}/decision", leas), lea.token(), yes)
                .andExpect(status().isNotFound());
        call(post(WORKFORCE + "/team-absences/{id}/decision", carlos), ada.token(), yes)
                .andExpect(status().isForbidden());
        call(post(WORKFORCE + "/team-absences/{id}/decision", carlos), manager, yes)
                .andExpect(status().isOk());

        call(get(WORKFORCE + "/my-absences"), TestTokens.staffOf(company, "ABSENCES_OWN"), null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("WORKFORCE_NO_EMPLOYEE_CARD"));
    }

    @Test
    void theCompanySetsBalancesAndCalendar() throws Exception {
        call(
                        put(WORKFORCE + "/leave-accounts/{id}", ada.id()),
                        manager,
                        new LeaveAccountRequest(
                                LocalDate.of(2027, 3, 1),
                                new BigDecimal("40"),
                                new BigDecimal("-4"),
                                new BigDecimal("120"),
                                null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vacation.available").value(40.0))
                .andExpect(jsonPath("$.vacation.yearEnd").value(140.0))
                .andExpect(jsonPath("$.permit.available").value(-4.0));
        call(get(WORKFORCE + "/leave-accounts"), manager, null)
                .andExpect(jsonPath("$.length()").value(4));

        call(
                        put(WORKFORCE + "/calendar"),
                        manager,
                        new WorkCalendarDto(
                                Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY),
                                List.of(new WorkCalendarDto.ClosureDto(MONDAY, "Patrono"))))
                .andExpect(status().isOk());
        call(get(MARCH), ada.token(), null)
                .andExpect(jsonPath("$.days[0].holiday").value("Patrono"))
                .andExpect(jsonPath("$.days[1].hours").value(10.0))
                .andExpect(jsonPath("$.days[4].hours").value(0));
        call(get(WORKFORCE + "/calendar"), ada.token(), null).andExpect(status().isForbidden());
    }

    @Test
    void reportsShowMarginsHoursAndWhoIsFree() throws Exception {
        JsonNode project = createProject(manager, line(null, ada.id(), "10"), line(null, bea.id(), "5"));
        UUID work = UUID.fromString(project.at("/lines/0/id").asString());
        approve(hours(work, 4, "8"));
        BigDecimal hourly = TenantContext.callAs(
                company, () -> pay.hourlyCosts().get(ada.id()).getFirst().hourlyCost());
        BigDecimal cost = hourly.multiply(new BigDecimal(32)).setScale(2, RoundingMode.HALF_UP);

        RequestPostProcessor boss = TestTokens.staffOf(company, "CONSULTING_MANAGE", "SALARIES_MANAGE");
        String margins = CONSULTING + "/reports/MARGIN_BY_PROJECT?from=2027-03-01&to=2027-03-01";
        call(get(margins), manager, null).andExpect(status().isForbidden());
        call(get(margins), boss, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(1))
                .andExpect(jsonPath("$.rows[0][2]").value("32.00"))
                .andExpect(jsonPath("$.rows[0][3]").value("1600.00"))
                .andExpect(jsonPath("$.rows[0][4]").value(cost.toPlainString()))
                .andExpect(jsonPath("$.totals[6]")
                        .value(new BigDecimal("1600.00").subtract(cost).toPlainString()));
        call(get(CONSULTING + "/reports/MARGIN_BY_CONSULTANT?from=2027-01-01&to=2027-02-01"), boss, null)
                .andExpect(jsonPath("$.rows.length()").value(0));
        call(get(CONSULTING + "/reports/MARGIN_BY_CONSULTANT"), boss, null)
                .andExpect(jsonPath("$.rows[0][0]").value("Ada Prova"))
                .andExpect(jsonPath("$.rows[0][3]").value("1600.00"));
        call(get(CONSULTING + "/reports/UTILIZATION?from=2027-04-01"), manager, null)
                .andExpect(status().isUnprocessableContent());
        // Lea vede il suo gruppo: se stessa, Ada e Bea. Ada ha 8 giorni lavorabili fino al 10 marzo.
        JsonNode used = read(call(get(CONSULTING + "/reports/UTILIZATION"), lea.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(3)));
        assertThat(used.at("/rows/0").toString()).isEqualTo("[\"Ada Prova\",\"64.00\",\"32.00\",\"0\",\"0\",\"50.0\"]");

        // Il budget rimasto di Ada, 6 giorni senza una fine, la occupa dal 10 al 17; poi e' libera.
        JsonNode free = read(call(get(CONSULTING + "/reports/AVAILABILITY?weeks=3"), manager, null)
                .andExpect(status().isOk()));
        assertThat(free.at("/rows/0/2").asString()).isEqualTo("2027-03-22");
        assertThat(free.at("/rows/0/3").asString()).isEqualTo("0.0");
        assertThat(free.at("/rows/0/4").asString()).isEqualTo("16.0");
        assertThat(free.at("/rows/0/5").asString()).isEqualTo("40.0");
        // Meta' tempo previsto sulla riga: vince sul budget.
        ProjectLineRequest half = new ProjectLineRequest(
                work, ada.id(), "Sviluppo", WorkUnit.MONTH, BigDecimal.TEN, BigDecimal.TEN, null, null, 50);
        call(put(CONSULTING + "/projects/{id}", id(project)), manager, project(half))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].allocationPercent").value(50));
        call(get(CONSULTING + "/reports/AVAILABILITY?weeks=2"), manager, null)
                .andExpect(jsonPath("$.rows[0][4]").value("20.0"));
        byte[] file = mvc.perform(get(CONSULTING + "/reports/AVAILABILITY/export?format=XLSX")
                        .with(manager))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        assertThat(new String(file, 0, 2, StandardCharsets.US_ASCII)).isEqualTo("PK");
    }

    @Test
    void payrollGetsApprovedHoursOrTheCalendar() throws Exception {
        UUID work = UUID.fromString(createProject(manager, line(null, ada.id(), "30"))
                .at("/lines/0/id")
                .asString());
        call(
                        post(WORKFORCE + "/team-absences/employees/{id}", ada.id()),
                        manager,
                        absence(LeaveType.SICKNESS, "2027-03-15", "2027-03-16", null))
                .andExpect(status().isCreated());
        String march = WORKFORCE + "/attendance/2027-03-01?view=TOTALS";
        // Solo Ada ha un contratto. Senza ore scritte vale il calendario: 22 giorni meno due di malattia.
        call(get(march), manager, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(1))
                .andExpect(jsonPath("$.rows[0][2]").value("176.00"))
                .andExpect(jsonPath("$.rows[0][3]").value("160.00"))
                .andExpect(jsonPath("$.rows[0][7]").value("16.00"))
                .andExpect(jsonPath("$.rows[0][12]").value("Calendario"));

        approve(hours(work, 5, "9"));
        call(get(march), manager, null)
                .andExpect(jsonPath("$.rows[0][3]").value("45.00"))
                // Un'ora in piu' nei 5 giorni; gli altri 15 lavorabili non sono giustificati.
                .andExpect(jsonPath("$.rows[0][4]").value("5.00"))
                .andExpect(jsonPath("$.rows[0][11]").value("120.00"));
        String days = mvc.perform(get(WORKFORCE + "/attendance/2027-03-01/export?view=DAYS&format=CSV")
                        .with(manager))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(days).contains("Malattia").contains("Pasquetta").contains("9,00");
        call(get(march), ada.token(), null).andExpect(status().isForbidden());
    }

    // --- supporto ------------------------------------------------------------------------------

    private void approve(TimesheetRequest hours) throws Exception {
        call(put(MARCH), ada.token(), hours).andExpect(status().isOk());
        UUID sheet = id(read(call(post(MARCH + "/submit"), ada.token(), null).andExpect(status().isOk())));
        call(post(CONSULTING + "/team-timesheets/{id}/decision", sheet), lea.token(), new DecisionRequest(true, null))
                .andExpect(status().isOk());
    }

    private Person person(String name, SystemRole role, @Nullable UUID managerId) {
        UUID user = users.addMember(new CreateUserRequest(
                        name.toLowerCase(Locale.ROOT) + "@" + company + ".example",
                        name,
                        "Password-molto-lunga-1",
                        Set.of(role)))
                .userId();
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
                        managerId,
                        user,
                        null,
                        true))
                .id();
        String[] permissions = role.permissions().stream().map(Permission::name).toArray(String[]::new);
        return new Person(id, TestTokens.userOf(company, user, permissions));
    }

    private JsonNode createProject(RequestPostProcessor who, ProjectLineRequest... lines) throws Exception {
        return read(call(post(CONSULTING + "/projects"), who, project(lines)).andExpect(status().isCreated()));
    }

    private ProjectRequest project(ProjectLineRequest... lines) {
        return new ProjectRequest(client, null, "Portale", null, null, null, null, false, List.of(lines));
    }

    private static ProjectLineRequest line(@Nullable UUID id, UUID person, String budget) {
        return new ProjectLineRequest(
                id, person, "Sviluppo", WorkUnit.DAY, new BigDecimal("400"), new BigDecimal(budget), null, null, null);
    }

    private static TimeEntryDto entry(LocalDate day, UUID work, String hours) {
        return new TimeEntryDto(day, work, new BigDecimal(hours));
    }

    private static TimesheetRequest hours(UUID work, int days, String hours) {
        return new TimesheetRequest(MONDAY.datesUntil(MONDAY.plusDays(days))
                .map(day -> entry(day, work, hours))
                .toList());
    }

    private static AbsenceRequest absence(LeaveType type, String from, String to, @Nullable String hours) {
        return new AbsenceRequest(
                type,
                LocalDate.parse(from),
                LocalDate.parse(to),
                hours == null ? null : new BigDecimal(hours),
                null,
                null);
    }

    private void refused(TimeEntryDto... entries) throws Exception {
        call(put(MARCH), ada.token(), new TimesheetRequest(List.of(entries)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CONSULTING_INVALID_HOURS"));
    }

    private ResultActions budgetUsed(String days) throws Exception {
        ResultActions projects = call(get(CONSULTING + "/projects"), manager, null);
        assertThat(read(projects).at("/0/lines/0/used").decimalValue()).isEqualByComparingTo(days);
        return projects;
    }

    private List<String> mails(UUID person) {
        return jdbc.queryForList(
                "select recipient_email from notification where reference_id = ?", String.class, person);
    }

    private ResultActions call(MockHttpServletRequestBuilder request, RequestPostProcessor who, @Nullable Object body)
            throws Exception {
        request.with(who);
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
}
