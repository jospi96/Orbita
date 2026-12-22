package it.orbita.helpdesk;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.agenda.dto.BookAppointmentRequest;
import it.orbita.agenda.dto.CategoryRequest;
import it.orbita.agenda.dto.CreateOperatorRequest;
import it.orbita.agenda.dto.CreateServiceRequest;
import it.orbita.agenda.dto.ServicePhaseDto;
import it.orbita.agenda.model.BookingChannel;
import it.orbita.agenda.service.BookingService;
import it.orbita.agenda.service.CatalogService;
import it.orbita.agenda.service.StaffService;
import it.orbita.customer.dto.IdentifyCustomerRequest;
import it.orbita.customer.event.CustomerMessageRequested;
import it.orbita.customer.service.CustomerService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.support.MovableClock;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateLocationRequest;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.LocationService;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Area cliente del salone: account, appuntamenti, disdetta e richieste di assistenza con le API vere. */
@SpringBootTest(properties = "orbita.shop.base-url=https://app.example/")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
@Import(MovableClock.Config.class)
class CustomerAreaIntegrationTest {

    private static final String AREA = "/api/v1/customer-area";
    private static final String STAFF = "/api/v1/support/requests";
    private static final Pattern LINK_TOKEN = Pattern.compile("token=([\\w-]+)");

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    MovableClock clock;

    @Autowired
    TenantService tenants;

    @Autowired
    LocationService locations;

    @Autowired
    CatalogService catalog;

    @Autowired
    StaffService staff;

    @Autowired
    CustomerService customers;

    @Autowired
    BookingService booking;

    @Autowired
    ApplicationEvents events;

    private UUID salon;
    private UUID location;
    private UUID operator;
    private UUID service;
    private UUID giulia;

    @BeforeEach
    void createSalon() {
        clock.advance(Duration.ofHours(1)); // riparte da zero anche il limite ai tentativi
        salon = salon();
        TenantContext.runAs(salon, () -> {
            location = locations
                    .create(new CreateLocationRequest("Centro", "Via Roma 1", List.of()))
                    .id();
            UUID category =
                    catalog.createCategory(new CategoryRequest("Donna test", 9)).id();
            service = catalog.createService(new CreateServiceRequest(
                            "Piega test",
                            category,
                            new BigDecimal("20.00"),
                            List.of(new ServicePhaseDto("Piega", 30, true)),
                            Set.of()))
                    .id();
            operator = staff.createOperator(new CreateOperatorRequest("Anna", 1, Set.of(location), Set.of()))
                    .id();
            giulia = customers
                    .identify(new IdentifyCustomerRequest(
                            "Giulia", "Rossi", "333 1234567", "Giulia@example.com", true, false))
                    .id();
        });
    }

    @Test
    void appointmentsAppearOnlyAfterTheEmailIsVerified() throws Exception {
        UUID appointment = book(inDays(7));
        String session = register("giulia@example.com");
        customer(get(AREA + "/appointments"), session, "").andExpect(jsonPath("$", hasSize(0)));
        customer(post(AREA + "/appointments/" + appointment + "/cancel"), session, "")
                .andExpect(status().isNotFound());

        customer(post(AREA + "/account/verification/confirm"), null, "{\"token\":\"" + lastLink("verify") + "\"}")
                .andExpect(status().isNoContent());
        customer(get(AREA + "/appointments"), session, "")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].operatorName").value("Anna"))
                .andExpect(jsonPath("$[0].locationName").value("Centro"))
                .andExpect(jsonPath("$[0].services", contains("Piega test")))
                .andExpect(jsonPath("$[0].cancellableUntil").isNotEmpty());
        customer(post(AREA + "/appointments/" + appointment + "/cancel"), session, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellableUntil").isEmpty());
    }

    @Test
    void anAppointmentBookedWithTheAccountIsHisAndTooLateItCannotBeCancelled() throws Exception {
        String session = register("altra@example.com");
        UUID account = UUID.fromString(
                read(customer(get(AREA + "/account"), session, "")).get("id").asString());
        UUID appointment = TenantContext.callAs(
                salon,
                () -> booking.book(request(clock.instant().plus(30, ChronoUnit.MINUTES)), account)
                        .id());
        customer(get(AREA + "/appointments"), session, "")
                .andExpect(jsonPath("$[0].id").value(appointment.toString()))
                .andExpect(jsonPath("$[0].cancellableUntil").isEmpty());
        customer(post(AREA + "/appointments/" + appointment + "/cancel"), session, "")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("AGENDA_CANCELLATION_TOO_LATE"));
    }

    @Test
    void aSupportRequestGoesBackAndForthUntilItIsClosed() throws Exception {
        UUID appointment = book(inDays(3));
        String session = register("giulia@example.com");
        customer(post(AREA + "/account/verification/confirm"), null, "{\"token\":\"" + lastLink("verify") + "\"}");

        JsonNode opened = read(customer(post(AREA + "/support"), session, """
                        {"topic":"APPOINTMENT","reference":"%s","subject":"Colore","message":"Posso cambiare?"}
                        """.formatted(appointment))
                .andExpect(status().isCreated()));
        String id = opened.get("id").asString();
        assertThat(opened.get("referenceLabel").asString()).startsWith("Appuntamento del ");

        staff(get(STAFF).param("status", "OPEN"), "")
                .andExpect(jsonPath("$.open").value(1))
                .andExpect(jsonPath("$.items[0].customerName").value("Giulia Rossi"));
        staff(post(STAFF + "/" + id + "/messages"), "{\"message\":\"Certo, 100% si'\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ANSWERED"))
                .andExpect(jsonPath("$.customerEmail").value("giulia@example.com"));
        assertThat(events.stream(CustomerMessageRequested.class).reduce((first, last) -> last))
                .get()
                .satisfies(email -> {
                    assertThat(email.tenantId()).isEqualTo(salon);
                    assertThat(email.subject()).contains("Colore");
                    assertThat(email.body()).contains("Certo, 100% si'");
                });

        customer(post(AREA + "/support/" + id + "/messages"), session, "{\"message\":\"Grazie\"}")
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.messages", hasSize(3)))
                .andExpect(jsonPath("$.messages[1].fromStaff").value(true));
        staff(post(STAFF + "/" + id + "/close"), "")
                .andExpect(jsonPath("$.status").value("CLOSED"));
        customer(post(AREA + "/support/" + id + "/messages"), session, "{\"message\":\"Ancora\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SUPPORT_REQUEST_CLOSED"));
        staff(post(STAFF + "/" + id + "/reopen"), "")
                .andExpect(jsonPath("$.status").value("OPEN"));
        customer(post(AREA + "/support/" + id + "/close"), session, "")
                .andExpect(jsonPath("$.status").value("CLOSED"));
        staff(get(STAFF), "").andExpect(jsonPath("$.open").value(0));
    }

    @Test
    void requestsArePrivateToTheCustomerAndTheCompany() throws Exception {
        UUID appointment = book(inDays(3));
        String session = register("altra@example.com");
        String about = """
                {"topic":"%s","reference":"%s","subject":"Aiuto","message":"Testo"}
                """;
        customer(post(AREA + "/support"), session, about.formatted("APPOINTMENT", appointment))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SUPPORT_INVALID_REFERENCE"));
        customer(post(AREA + "/support"), session, about.formatted("ORDER", "inventato"))
                .andExpect(status().isUnprocessableContent());
        customer(post(AREA + "/support"), null, about.formatted("OTHER", "")).andExpect(status().isUnauthorized());
        String id = read(customer(post(AREA + "/support"), session, about.formatted("OTHER", ""))
                        .andExpect(status().isCreated()))
                .get("id")
                .asString();

        String stranger = register("terza@example.com");
        customer(get(AREA + "/support"), stranger, "").andExpect(jsonPath("$", hasSize(0)));
        customer(post(AREA + "/support/" + id + "/messages"), stranger, "{\"message\":\"x\"}")
                .andExpect(status().isNotFound());
        mvc.perform(get(STAFF + "/" + id).with(TestTokens.staffOf(salon(), "SUPPORT_MANAGE")))
                .andExpect(status().isNotFound());
        mvc.perform(get(STAFF).with(TestTokens.staffOf(salon, "AGENDA_VIEW_ALL")))
                .andExpect(status().isForbidden());
        mvc.perform(get(STAFF).header(TenantFilter.HEADER, salon)).andExpect(status().isUnauthorized());
    }

    @Test
    void aGuestAsksAQuestionAndFollowsItWithTheLink() throws Exception {
        questionsGoTo("titolare@example.com");
        String ask = """
                {"name":"Marta Neri","email":"%s","message":"Siete aperti lunedi'?"}
                """;
        JsonNode opened = read(customer(post(AREA + "/questions"), null, ask.formatted("Marta@example.com"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.conversation.status").value("OPEN")));
        assertThat(emailsTo("titolare@example.com"))
                .singleElement()
                .satisfies(email -> assertThat(email.body()).contains("marta@example.com", "Siete aperti lunedi'?"));
        assertThat(emailsTo("marta@example.com"))
                .singleElement()
                .satisfies(email -> assertThat(email.body()).doesNotContain("Siete aperti"));
        String url = AREA + "/questions/" + opened.get("token").asString();
        String id = opened.get("conversation").get("id").asString();

        staff(get(STAFF + "/" + id), "")
                .andExpect(jsonPath("$.guest").value(true))
                .andExpect(jsonPath("$.customerEmail").value("marta@example.com"));
        staff(post(STAFF + "/" + id + "/messages"), "{\"message\":\"No, dal martedi'\"}")
                .andExpect(status().isOk());
        assertThat(emailsTo("marta@example.com"))
                .last()
                .satisfies(email -> assertThat(email.body())
                        .contains("https://app.example/prenota/domande/"
                                + opened.get("token").asString() + "?salone=" + salon));
        customer(get(url), null, "")
                .andExpect(jsonPath("$.messages[1].fromStaff").value(true));
        customer(post(url + "/messages"), null, "{\"message\":\"Grazie\"}")
                .andExpect(jsonPath("$.status").value("OPEN"));

        // Il link vale solo per la sua azienda; con l'account compare dopo la verifica dell'email.
        mvc.perform(get(url).header(TenantFilter.HEADER, salon())).andExpect(status().isNotFound());
        customer(get(AREA + "/questions/inventato"), null, "").andExpect(status().isNotFound());
        String session = register("marta@example.com");
        customer(get(AREA + "/support"), session, "").andExpect(jsonPath("$", hasSize(0)));
        customer(post(AREA + "/support/" + id + "/close"), session, "").andExpect(status().isNotFound());
        customer(post(AREA + "/account/verification/confirm"), null, "{\"token\":\"" + lastLink("verify") + "\"}");
        customer(get(AREA + "/support"), session, "")
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @Test
    void questionsNeedAnAddressAndHaveALimit() throws Exception {
        String ask = """
                {"name":"Marta","email":"%s","message":"Ciao"}
                """;
        customer(post(AREA + "/questions"), null, ask.formatted("non-email")).andExpect(status().isBadRequest());
        for (int i = 0; i < 3; i++) {
            customer(post(AREA + "/questions"), null, ask.formatted("marta@example.com"))
                    .andExpect(status().isCreated());
        }
        customer(post(AREA + "/questions"), null, ask.formatted("marta@example.com"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("SUPPORT_TOO_MANY_MESSAGES"));
    }

    @Test
    void theForgottenPasswordIsChangedFromTheSalon() throws Exception {
        register("giulia@example.com");
        customer(post(AREA + "/account/password-reset"), null, "{\"email\":\"giulia@example.com\"}")
                .andExpect(status().isNoContent());
        customer(
                        post(AREA + "/account/password-reset/confirm"),
                        null,
                        "{\"token\":\"" + lastLink("reset") + "\",\"password\":\"un'altra password\"}")
                .andExpect(status().isNoContent());
        customer(post(AREA + "/account/login"), null, login("password-lunga")).andExpect(status().isUnauthorized());
        customer(post(AREA + "/account/login"), null, login("un'altra password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.emailVerified").value(true));
        customer(post(AREA + "/account/register"), null, registration("Giulia@example.com"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("account")));
    }

    // --- supporto ------------------------------------------------------------------------------

    private UUID salon() {
        return tenants.create(new CreateTenantRequest(
                        "Salone " + UUID.randomUUID(), Sector.HAIRDRESSER, Set.of(ModuleCode.AGENDA)))
                .id();
    }

    private Instant inDays(int days) {
        return ZonedDateTime.ofInstant(clock.instant(), ZoneId.of("Europe/Rome"))
                .plusDays(days)
                .with(LocalTime.of(10, 0))
                .toInstant();
    }

    private UUID book(Instant startsAt) {
        return TenantContext.callAs(salon, () -> booking.book(request(startsAt)).id());
    }

    private BookAppointmentRequest request(Instant startsAt) {
        return new BookAppointmentRequest(
                giulia, location, operator, startsAt, List.of(service), BookingChannel.STAFF, true);
    }

    private String register(String email) throws Exception {
        return read(customer(post(AREA + "/account/register"), null, registration(email))
                        .andExpect(status().isCreated()))
                .get("token")
                .asString();
    }

    private static String registration(String email) {
        return """
                {"email":"%s","firstName":"Giulia","lastName":"Rossi","password":"password-lunga"}
                """.formatted(email);
    }

    private static String login(String password) {
        return "{\"email\":\"giulia@example.com\",\"password\":\"" + password + "\"}";
    }

    private String lastLink(String page) {
        String body = events.stream(CustomerMessageRequested.class)
                .reduce((first, last) -> last)
                .orElseThrow()
                .body();
        assertThat(body).contains("https://app.example/prenota/account/" + page + "?salone=" + salon);
        Matcher matcher = LINK_TOKEN.matcher(body);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private ResultActions customer(MockHttpServletRequestBuilder request, String session, String body)
            throws Exception {
        if (session != null) {
            request.header("X-Shop-Account", session);
        }
        return mvc.perform(request.header(TenantFilter.HEADER, salon)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions staff(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(TestTokens.staffOf(salon, "SUPPORT_MANAGE"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private void questionsGoTo(String email) throws Exception {
        String url = "/api/v1/support/settings";
        String body = "{\"staffEmail\":\"" + email + "\",\"assistantEnabled\":true}";
        // Chi risponde soltanto non decide a chi arrivano le domande.
        staff(put(url), body).andExpect(status().isForbidden());
        mvc.perform(put(url).with(TestTokens.staffOf(salon, "LOCATIONS_CONFIGURE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipients[0]").value(email));
    }

    private List<CustomerMessageRequested> emailsTo(String address) {
        return events.stream(CustomerMessageRequested.class)
                .filter(email -> email.email().equals(address))
                .toList();
    }
}
