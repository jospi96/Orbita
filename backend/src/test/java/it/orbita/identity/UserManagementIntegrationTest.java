package it.orbita.identity;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Utenti, profili e permessi attraverso le API vere, con i token emessi dal login. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserManagementIntegrationTest {

    private static final String PASSWORD = "Password-di-prova-1";
    private static final String USERS = "/api/v1/users";
    private static final String PROFILES = "/api/v1/profiles";
    private static final String PLATFORM_USERS = "/api/v1/platform/users";

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    TenantService tenants;

    @Autowired
    UserService users;

    @Autowired
    JdbcTemplate jdbc;

    private UUID shop;
    private String adminEmail;
    private UUID adminId;
    private String admin;

    @BeforeEach
    void createShop() throws Exception {
        shop = tenant(ModuleCode.ECOMMERCE);
        adminEmail = email("admin");
        adminId = member(shop, adminEmail, SystemRole.ADMIN);
        admin = login(adminEmail);
    }

    /** Il database e' condiviso: altri test provano il primo avvio, quando un super admin non esiste ancora. */
    @AfterEach
    void removeSuperAdmins() {
        jdbc.update("delete from refresh_token where user_id in (select id from user_account where super_admin)");
        jdbc.update("delete from user_account where super_admin");
    }

    @Test
    void customProfileOpensOnlyItsSections() throws Exception {
        String profile = createProfile("Ordini", "ORDERS_MANAGE");
        String email = email("commessa");
        call(post(USERS), admin, user(email, "", profile))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.profiles[0].name").value("Ordini"))
                .andExpect(jsonPath("$.accountEditable").value(true));

        String clerk = login(email);
        call(get("/api/v1/shop-admin/orders"), clerk, null).andExpect(status().isOk());
        // Dati che servono alla pagina degli ordini, in sola lettura.
        call(get("/api/v1/shop-admin/storefronts"), clerk, null).andExpect(status().isOk());
        call(get("/api/v1/inventory/warehouses"), clerk, null).andExpect(status().isOk());
        for (String closed : List.of(
                "/api/v1/shop-admin/quotes",
                "/api/v1/shop-admin/discount-codes",
                "/api/v1/shop-admin/shipping-zones",
                "/api/v1/shop-admin/vat-rules",
                "/api/v1/catalog/products",
                "/api/v1/inventory/stock",
                "/api/v1/billing/documents",
                "/api/v1/reports/dashboard",
                "/api/v1/extensions",
                USERS,
                PROFILES)) {
            call(get(closed), clerk, null).andExpect(status().isForbidden());
        }
    }

    @Test
    void changingAProfileChangesThePermissionsOfWhoHasIt() throws Exception {
        String profile = createProfile("Contabile", "INVOICES_MANAGE");
        String email = email("contabile");
        call(post(USERS), admin, user(email, "", profile)).andExpect(status().isCreated());
        // Gestire le fatture comprende vederle.
        assertThat(permissions(email)).containsExactlyInAnyOrder("INVOICES_MANAGE", "INVOICES_READ");

        call(put(PROFILES + "/" + profile), admin, profile("Contabile", "REPORTS_VIEW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members").value(1));
        assertThat(permissions(email)).containsExactly("REPORTS_VIEW");

        call(delete(PROFILES + "/" + profile), admin, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDENTITY_PROFILE_IN_USE"));
    }

    @Test
    void profileNamesAndPermissionsAreChecked() throws Exception {
        String profile = createProfile("Magazzino", "INVENTORY_MANAGE");
        call(post(PROFILES), admin, profile("magazzino", "ORDERS_MANAGE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDENTITY_PROFILE_NAME_USED"));
        // Permesso di un modulo spento, e permesso che nessuna funzione usa ancora.
        call(post(PROFILES), admin, profile("Agenda", "AGENDA_VIEW_ALL")).andExpect(status().isBadRequest());
        call(post(PROFILES), admin, profile("Clienti", "CUSTOMERS_READ")).andExpect(status().isBadRequest());
        call(delete(PROFILES + "/" + profile), admin, null).andExpect(status().isNoContent());
    }

    @Test
    void catalogOffersOnlyWhatTheCompanyUses() throws Exception {
        JsonNode catalog = read(call(get(PROFILES), admin, null).andExpect(status().isOk()));
        Set<String> roles = catalog.get("roles")
                .valueStream()
                .map(role -> role.get("role").asString())
                .collect(Collectors.toSet());
        assertThat(roles).contains("ADMIN", "MANAGER", "ACCOUNTANT").doesNotContain("OPERATOR", "RECEPTIONIST");
        assertThat(texts(catalog.get("permissions")))
                .contains("ORDERS_MANAGE", "USERS_MANAGE")
                .doesNotContain("AGENDA_VIEW_ALL", "CUSTOMERS_READ");
    }

    @Test
    void whoManagesUsersCannotGiveMorePermissionsThanTheyHave() throws Exception {
        String profile = createProfile("Personale", "USERS_MANAGE", "ORDERS_MANAGE");
        String email = email("personale");
        call(post(USERS), admin, user(email, "", profile)).andExpect(status().isCreated());
        String staffManager = login(email);

        call(post(USERS), staffManager, user(email("complice"), "\"ADMIN\"", null))
                .andExpect(notGrantable());
        call(post(PROFILES), staffManager, profile("Tutto", "INVOICES_READ")).andExpect(notGrantable());
        call(put(PROFILES + "/" + profile), staffManager, profile("Personale", "USERS_MANAGE", "REPORTS_VIEW"))
                .andExpect(notGrantable());
        // Nemmeno toccare chi ha piu' permessi, per esempio cambiando la password dell'amministratore.
        call(put(USERS + "/" + adminId + "/password"), staffManager, "{\"password\": \"" + PASSWORD + "\"}")
                .andExpect(notGrantable());
        call(post(USERS + "/" + adminId + "/suspend"), staffManager, null).andExpect(notGrantable());
        call(delete(USERS + "/" + adminId), staffManager, null).andExpect(notGrantable());
        call(put(USERS + "/" + adminId), staffManager, user(email("altra"), "\"ADMIN\"", null))
                .andExpect(notGrantable());

        call(post(USERS), staffManager, user(email("collega"), "\"ORDER_CLERK\"", null))
                .andExpect(notGrantable());
        String orders = createProfile("Solo ordini", "ORDERS_MANAGE");
        call(post(USERS), staffManager, user(email("collega"), "", orders)).andExpect(status().isCreated());
    }

    @Test
    void nobodyLocksThemselvesOrTheCompanyOut() throws Exception {
        call(post(USERS + "/" + adminId + "/suspend"), admin, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDENTITY_SELF_CHANGE"));
        call(put(USERS + "/" + adminId), admin, user(adminEmail, "\"MANAGER\"", null))
                .andExpect(jsonPath("$.code").value("IDENTITY_SELF_CHANGE"));
        // I propri dati invece si cambiano.
        call(put(USERS + "/" + adminId), admin, user(adminEmail, "\"ADMIN\"", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("333 1234567"));

        mvc.perform(delete(USERS + "/" + adminId).with(TestTokens.superAdmin()).header(TenantFilter.HEADER, shop))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDENTITY_LAST_ADMIN"));

        UUID second = member(shop, email("admin2"), SystemRole.ADMIN);
        call(delete(USERS + "/" + second), admin, null).andExpect(status().isNoContent());
    }

    @Test
    void suspendedMemberCannotSignInAnymore() throws Exception {
        String email = email("sospesa");
        UUID id = member(shop, email, SystemRole.MANAGER);
        String refreshToken = tokens(email, PASSWORD).get("refreshToken").asString();

        call(post(USERS + "/" + id + "/suspend"), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        signIn(email, PASSWORD).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"" + refreshToken + "\"}"))
                .andExpect(status().isForbidden());

        call(post(USERS + "/" + id + "/activate"), admin, null)
                .andExpect(jsonPath("$.active").value(true));
        signIn(email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void accountOfAnotherCompanyKeepsItsPassword() throws Exception {
        UUID other = tenant(ModuleCode.AGENDA);
        String email = email("condivisa");
        UUID id = member(other, email, SystemRole.ADMIN);
        // L'admin del negozio aggiunge un account gia' esistente: non deve potersene impadronire.
        call(post(USERS), admin, user(email, "\"MANAGER\"", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountEditable").value(false));

        call(put(USERS + "/" + id + "/password"), admin, "{\"password\": \"Rubata-12345\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDENTITY_ACCOUNT_SHARED"));
        call(put(USERS + "/" + id), admin, user(email("rubata"), "\"MANAGER\"", null))
                .andExpect(jsonPath("$.code").value("IDENTITY_ACCOUNT_SHARED"));

        // La sospensione qui non tocca l'altra azienda.
        call(post(USERS + "/" + id + "/suspend"), admin, null).andExpect(status().isOk());
        assertThat(tokens(email, PASSWORD).at("/user/tenantId").asString()).isEqualTo(other.toString());
    }

    @Test
    void profilesOfAnotherCompanyDoNotExistHere() throws Exception {
        String foreign = createProfile("Riservato", "ORDERS_MANAGE");
        UUID other = tenant(ModuleCode.ECOMMERCE);
        String email = email("altro-admin");
        member(other, email, SystemRole.ADMIN);
        String otherAdmin = login(email);

        call(post(USERS), otherAdmin, user(email("x"), "", foreign)).andExpect(status().isNotFound());
        call(put(PROFILES + "/" + foreign), otherAdmin, profile("Mio", "ORDERS_MANAGE"))
                .andExpect(status().isNotFound());
        call(delete(PROFILES + "/" + foreign), otherAdmin, null).andExpect(status().isNotFound());
        call(put(USERS + "/" + adminId), otherAdmin, user(adminEmail, "\"ADMIN\"", null))
                .andExpect(status().isNotFound());
        assertThat(read(call(get(PROFILES), otherAdmin, null)).get("profiles")).isEmpty();
    }

    @Test
    void userWithoutProfilesIsRejected() throws Exception {
        call(post(USERS), admin, user(email("nessuno"), "", null)).andExpect(status().isBadRequest());
    }

    @Test
    void adminResetsAPasswordAndTheUserChangesIt() throws Exception {
        String email = email("password");
        UUID id = member(shop, email, SystemRole.MANAGER);
        call(put(USERS + "/" + id + "/password"), admin, "{\"password\": \"Provvisoria-1\"}")
                .andExpect(status().isNoContent());
        signIn(email, PASSWORD).andExpect(status().isUnauthorized());

        String token =
                "Bearer " + tokens(email, "Provvisoria-1").get("accessToken").asString();
        String url = "/api/v1/auth/password";
        call(post(url), token, "{\"currentPassword\": \"sbagliata-1\", \"newPassword\": \"Definitiva-1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDENTITY_WRONG_CURRENT_PASSWORD"));
        call(post(url), token, "{\"currentPassword\": \"Provvisoria-1\", \"newPassword\": \"Definitiva-1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.tenantId").value(shop.toString()));
        signIn(email, "Definitiva-1").andExpect(status().isOk());
    }

    @Test
    void superAdminManagesEveryAccount() throws Exception {
        mvc.perform(get(PLATFORM_USERS).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isForbidden());

        platform(get(PLATFORM_USERS).param("q", adminEmail.toUpperCase(Locale.ROOT)), null)
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].access[0].tenantId").value(shop.toString()))
                .andExpect(jsonPath("$.items[0].access[0].roles[0]").value("ADMIN"));
        platform(get(PLATFORM_USERS).param("q", "%"), null)
                .andExpect(jsonPath("$.total").value(0));

        String renamed = email("rinominato");
        platform(
                        put(PLATFORM_USERS + "/" + adminId),
                        "{\"email\": \"%s\", \"displayName\": \"Nuovo\"}".formatted(renamed))
                .andExpect(status().isOk());
        platform(post(PLATFORM_USERS + "/" + adminId + "/suspend"), null)
                .andExpect(jsonPath("$.active").value(false));
        signIn(renamed, PASSWORD).andExpect(status().isUnauthorized());
        platform(post(PLATFORM_USERS + "/" + adminId + "/activate"), null)
                .andExpect(jsonPath("$.active").value(true));
        platform(put(PLATFORM_USERS + "/" + adminId + "/password"), "{\"password\": \"Reimpostata-1\"}")
                .andExpect(status().isNoContent());
        signIn(renamed, "Reimpostata-1").andExpect(status().isOk());

        String root = email("root");
        String body = "{\"email\": \"%s\", \"displayName\": \"Root\", \"password\": \"%s\"}".formatted(root, PASSWORD);
        JsonNode created = read(platform(post(PLATFORM_USERS), body).andExpect(status().isCreated()));
        platform(post(PLATFORM_USERS), body).andExpect(jsonPath("$.code").value("IDENTITY_EMAIL_ALREADY_USED"));
        JsonNode rootTokens = tokens(root, PASSWORD);
        assertThat(rootTokens.at("/user/superAdmin").asBoolean()).isTrue();
        call(
                        post(PLATFORM_USERS + "/" + created.get("id").asString() + "/suspend"),
                        "Bearer " + rootTokens.get("accessToken").asString(),
                        null)
                .andExpect(jsonPath("$.code").value("IDENTITY_SELF_CHANGE"));
    }

    private UUID tenant(ModuleCode module) {
        return tenants.create(
                        new CreateTenantRequest("Azienda " + UUID.randomUUID(), Sector.HAIRDRESSER, Set.of(module)))
                .id();
    }

    private UUID member(UUID tenant, String email, SystemRole role) {
        return users.addMemberToTenant(tenant, new CreateUserRequest(email, "Prova", PASSWORD, Set.of(role)))
                .userId();
    }

    private String createProfile(String name, String... permissions) throws Exception {
        return read(call(post(PROFILES), admin, profile(name, permissions)).andExpect(status().isCreated()))
                .get("id")
                .asString();
    }

    private Set<String> permissions(String email) throws Exception {
        return texts(tokens(email, PASSWORD).at("/user/permissions"));
    }

    private String login(String email) throws Exception {
        return "Bearer " + tokens(email, PASSWORD).get("accessToken").asString();
    }

    private JsonNode tokens(String email, String password) throws Exception {
        return read(signIn(email, password).andExpect(status().isOk()));
    }

    private ResultActions signIn(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password)));
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String bearer, String body) throws Exception {
        request.header(HttpHeaders.AUTHORIZATION, bearer);
        return mvc.perform(
                body == null
                        ? request
                        : request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions platform(MockHttpServletRequestBuilder request, String body) throws Exception {
        request.with(TestTokens.superAdmin());
        return mvc.perform(
                body == null
                        ? request
                        : request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private static ResultMatcher notGrantable() {
        return result -> {
            status().isForbidden().match(result);
            jsonPath("$.code").value("IDENTITY_PERMISSION_NOT_GRANTABLE").match(result);
        };
    }

    private static Set<String> texts(JsonNode array) {
        return array.valueStream().map(JsonNode::asString).collect(Collectors.toSet());
    }

    private static String email(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.it";
    }

    private static String user(String email, String roles, String profileId) {
        return """
                {"email": "%s", "displayName": "Prova", "phone": "333 1234567", "password": "%s",
                 "roles": [%s], "profileIds": [%s]}
                """.formatted(email, PASSWORD, roles, profileId == null ? "" : "\"" + profileId + "\"");
    }

    private static String profile(String name, String... permissions) {
        return "{\"name\": \"%s\", \"permissions\": [\"%s\"]}".formatted(name, String.join("\", \"", permissions));
    }
}
