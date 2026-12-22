package it.orbita.agenda;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.agenda.dto.BookAppointmentRequest;
import it.orbita.agenda.dto.CreateOperatorRequest;
import it.orbita.agenda.dto.CreateServiceRequest;
import it.orbita.agenda.dto.ServicePhaseDto;
import it.orbita.agenda.model.BookingChannel;
import it.orbita.agenda.service.BookingService;
import it.orbita.agenda.service.CatalogService;
import it.orbita.agenda.service.StaffService;
import it.orbita.customer.dto.IdentifyCustomerRequest;
import it.orbita.customer.service.CustomerService;
import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** L'admin del salone gestisce da solo sedi e staff, attraverso le API vere. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StaffAndLocationsIntegrationTest {

    private static final String PASSWORD = "Password-di-prova-1";
    private static final String LOCATIONS = "/api/v1/locations";
    private static final String STAFF = "/api/v1/agenda/staff-members";
    private static final String OPERATORS = "/api/v1/agenda/operators";
    private static final String USERS = "/api/v1/users";

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    TenantService tenants;

    @Autowired
    UserService users;

    @Autowired
    StaffService staff;

    @Autowired
    CatalogService catalog;

    @Autowired
    CustomerService customers;

    @Autowired
    BookingService booking;

    private UUID salon;
    private String admin;

    @BeforeEach
    void createSalon() throws Exception {
        salon = tenants.create(new CreateTenantRequest(
                        "Salone " + UUID.randomUUID(), Sector.HAIRDRESSER, Set.of(ModuleCode.AGENDA)))
                .id();
        admin = member(SystemRole.ADMIN);
    }

    @Test
    void salonAdminManagesTheLocations() throws Exception {
        String id = location("Centro");
        call(put(LOCATIONS + "/" + id), admin, "{\"name\": \"Centro storico\", \"address\": \"Via Roma 2\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Centro storico"))
                .andExpect(jsonPath("$.openingHours", hasSize(1)));

        call(post(LOCATIONS + "/" + id + "/close"), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        // Chi prenota non vede piu' la sede; l'admin si', per riaprirla.
        mvc.perform(get(LOCATIONS).header(TenantFilter.HEADER, salon)).andExpect(jsonPath("$", hasSize(0)));
        call(get(LOCATIONS + "?includeInactive=true"), admin, null).andExpect(jsonPath("$", hasSize(1)));
        call(post(LOCATIONS + "/" + id + "/reopen"), admin, null)
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void locationsAreClosedToWhoCannotConfigureThemAndToOtherCompanies() throws Exception {
        String id = location("Centro");
        String operator = member(SystemRole.OPERATOR);
        String body = "{\"name\": \"Altra\"}";
        call(post(LOCATIONS), operator, body).andExpect(status().isForbidden());
        call(put(LOCATIONS + "/" + id), operator, body).andExpect(status().isForbidden());
        call(post(LOCATIONS + "/" + id + "/close"), operator, null).andExpect(status().isForbidden());
        call(get(LOCATIONS + "?includeInactive=true"), operator, null).andExpect(status().isForbidden());

        createSalon();
        call(put(LOCATIONS + "/" + id), admin, body).andExpect(status().isNotFound());
        call(post(STAFF), admin, newMember(email(), staff(id, true))).andExpect(status().isNotFound());
    }

    @Test
    void aNewUserIsReadyToWorkInTheAgenda() throws Exception {
        String location = location("Centro");
        String email = email();
        String userId = text(
                call(post(STAFF), admin, newMember(email, staff(location, true)))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.roles[0]").value("OPERATOR")),
                "userId");

        JsonNode operator = read(call(get(OPERATORS), admin, null)).get(0);
        assertThat(operator.get("userId").asString()).isEqualTo(userId);
        assertThat(operator.get("displayName").asString()).isEqualTo("Bea Prova");
        // Turni uguali agli orari della sede.
        call(get(OPERATORS + "/" + operator.get("id").asString() + "/shifts"), admin, null)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].dayOfWeek").value("TUESDAY"));
        login(email);
    }

    @Test
    void nothingIsCreatedWhenTheAgendaDataAreWrong() throws Exception {
        location("Centro");
        String email = email();
        call(post(STAFF), admin, newMember(email, staff(UUID.randomUUID().toString(), false)))
                .andExpect(status().isNotFound());
        call(get(USERS), admin, null).andExpect(jsonPath("$", hasSize(1)));
        call(
                        post(STAFF),
                        member(SystemRole.MANAGER),
                        newMember(email, staff(UUID.randomUUID().toString(), false)))
                .andExpect(status().isForbidden());
    }

    @Test
    void anExistingOperatorIsLinkedInsteadOfDuplicated() throws Exception {
        UUID location = UUID.fromString(location("Centro"));
        UUID carla = inSalon(() -> staff.createOperator(new CreateOperatorRequest("Carla", 1, Set.of(location), null)))
                .id();
        String linked =
                staff(location.toString(), false).replace("\"operatorId\": null", "\"operatorId\": \"" + carla + "\"");
        String userId =
                text(call(post(STAFF), admin, newMember(email(), linked)).andExpect(status().isCreated()), "userId");
        call(get(OPERATORS), admin, null)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(carla.toString()))
                .andExpect(jsonPath("$[0].userId").value(userId));

        // Lo stesso operatore non puo' andare a un secondo utente.
        call(post(STAFF), admin, newMember(email(), linked)).andExpect(status().is4xxClientError());

        call(delete(STAFF + "/" + userId), admin, null).andExpect(status().isNoContent());
        call(get(OPERATORS), admin, null).andExpect(jsonPath("$", hasSize(0)));
        call(put(STAFF + "/" + userId), admin, staff(location.toString(), false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(carla.toString()))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void upcomingAppointmentsAreNotLost() throws Exception {
        String location = location("Centro");
        String userId = text(call(post(STAFF), admin, newMember(email(), staff(location, true))), "userId");
        book(UUID.fromString(location));

        call(post(LOCATIONS + "/" + location + "/close"), admin, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AGENDA_LOCATION_HAS_APPOINTMENTS"));
        call(delete(STAFF + "/" + userId), admin, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AGENDA_OPERATOR_HAS_APPOINTMENTS"));

        // Chi lascia l'azienda resta in agenda per spostare gli appuntamenti, ma non si prenota piu'.
        call(delete(USERS + "/" + userId), admin, null).andExpect(status().isNoContent());
        call(get(OPERATORS), admin, null)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].bookableOnline").value(false));
    }

    @Test
    void whoLeavesTheCompanyLeavesTheAgenda() throws Exception {
        String location = location("Centro");
        String userId = text(call(post(STAFF), admin, newMember(email(), staff(location, true))), "userId");
        call(delete(USERS + "/" + userId), admin, null).andExpect(status().isNoContent());
        call(get(OPERATORS), admin, null).andExpect(jsonPath("$", hasSize(0)));
    }

    private void book(UUID location) {
        inSalon(() -> {
            UUID category = catalog.listSkills().getFirst().categoryId();
            UUID service = catalog.createService(new CreateServiceRequest(
                            "Prova",
                            category,
                            new BigDecimal("10.00"),
                            List.of(new ServicePhaseDto("Prova", 30, true)),
                            Set.of()))
                    .id();
            UUID customer = customers
                    .identify(new IdentifyCustomerRequest("Giulia", "Rossi", "3331234567", null, true, false))
                    .id();
            return booking.book(new BookAppointmentRequest(
                    customer,
                    location,
                    staff.listOperators().getFirst().id(),
                    Instant.now().plusSeconds(7 * 86_400),
                    List.of(service),
                    BookingChannel.STAFF,
                    true));
        });
    }

    private <T> T inSalon(Supplier<T> action) {
        TenantContext.set(salon);
        try {
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }

    private String location(String name) throws Exception {
        String body = """
                {"name": "%s", "address": "Via Roma 1",
                 "openingHours": [{"dayOfWeek": "TUESDAY", "opensAt": "09:00", "closesAt": "19:00"}]}
                """.formatted(name);
        return text(call(post(LOCATIONS), admin, body).andExpect(status().isCreated()), "id");
    }

    private String member(SystemRole role) throws Exception {
        String email = email();
        users.addMemberToTenant(salon, new CreateUserRequest(email, "Prova", PASSWORD, Set.of(role)));
        return login(email);
    }

    private String login(String email) throws Exception {
        ResultActions result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isOk());
        return "Bearer " + text(result, "accessToken");
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String bearer, String body) throws Exception {
        request.header(HttpHeaders.AUTHORIZATION, bearer);
        return mvc.perform(
                body == null
                        ? request
                        : request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private String text(ResultActions result, String field) throws Exception {
        return read(result).get(field).asString();
    }

    private static String email() {
        return "staff-" + UUID.randomUUID() + "@test.it";
    }

    private static String staff(String location, boolean shifts) {
        return """
                {"operatorId": null, "displayName": "", "locationIds": ["%s"], "skillIds": [],
                 "bookableOnline": true, "color": "#2563EB", "shiftsFromOpeningHours": %s}
                """.formatted(location, shifts);
    }

    private static String newMember(String email, String staff) {
        return """
                {"user": {"email": "%s", "displayName": "Bea Prova", "password": "%s", "roles": ["OPERATOR"]},
                 "staff": %s}
                """.formatted(email, PASSWORD, staff);
    }
}
