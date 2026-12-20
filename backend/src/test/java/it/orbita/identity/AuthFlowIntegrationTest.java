package it.orbita.identity;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Login, permessi e refresh token attraverso le API vere, su H2. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFlowIntegrationTest {

    private static final String PASSWORD = "Password-di-prova-1";

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    TenantService tenants;

    @Autowired
    UserService users;

    private UUID salon;
    private String adminEmail;
    private String operatorEmail;

    @BeforeEach
    void createSalonWithStaff() {
        salon = tenants.create(new CreateTenantRequest(
                        "Salone " + UUID.randomUUID(), Sector.HAIRDRESSER, Set.of(ModuleCode.AGENDA)))
                .id();
        adminEmail = "admin-" + UUID.randomUUID() + "@test.it";
        operatorEmail = "operatore-" + UUID.randomUUID() + "@test.it";
        users.addMemberToTenant(salon, new CreateUserRequest(adminEmail, "Admin", PASSWORD, Set.of(SystemRole.ADMIN)));
        users.addMemberToTenant(
                salon, new CreateUserRequest(operatorEmail, "Operatore", PASSWORD, Set.of(SystemRole.OPERATOR)));
    }

    @Test
    void loginGivesATokenScopedToTheSalon() throws Exception {
        JsonNode tokens = login(adminEmail, PASSWORD);

        assertThat(tokens.get("tokenType").asString()).isEqualTo("Bearer");
        assertThat(tokens.at("/user/tenantId").asString()).isEqualTo(salon.toString());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(tokens)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(adminEmail))
                .andExpect(jsonPath("$.roles[0]").value("ADMIN"))
                // Senza il modulo e-commerce l'admin non vede i permessi del catalogo.
                .andExpect(jsonPath("$.permissions").value(hasItem("USERS_MANAGE")))
                .andExpect(jsonPath("$.permissions").value(not(hasItem("PRODUCTS_MANAGE"))));
        mvc.perform(get("/api/v1/users").header("Authorization", bearer(tokens)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void wrongPasswordIsRejectedWithoutSayingWhy() throws Exception {
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(adminEmail, "sbagliata-123")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("IDENTITY_INVALID_CREDENTIALS"));
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials("nessuno@test.it", PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("IDENTITY_INVALID_CREDENTIALS"));
    }

    @Test
    void tooManyWrongLoginsBlockTheEmailForAWhile() throws Exception {
        String email = "bloccato-" + UUID.randomUUID() + "@test.it";
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(credentials(email, "sbagliata-123")))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(email, "sbagliata-123")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("IDENTITY_TOO_MANY_LOGIN_ATTEMPTS"));
    }

    @Test
    void operatorCannotManageUsers() throws Exception {
        JsonNode tokens = login(operatorEmail, PASSWORD);

        mvc.perform(get("/api/v1/users").header("Authorization", bearer(tokens)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void staffTokenIgnoresOtherSalons() throws Exception {
        JsonNode tokens = login(adminEmail, PASSWORD);

        mvc.perform(get("/api/v1/locations")
                        .header("Authorization", bearer(tokens))
                        .header(TenantFilter.HEADER, UUID.randomUUID()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TENANT_MISMATCH"));
    }

    @Test
    void refreshTokenWorksOnceAndReuseRevokesTheSession() throws Exception {
        JsonNode first = login(adminEmail, PASSWORD);
        String firstRefresh = first.get("refreshToken").asString();

        JsonNode second = refresh(firstRefresh, 200);
        assertThat(second.get("refreshToken").asString()).isNotEqualTo(firstRefresh);

        refresh(firstRefresh, 401);
        refresh(second.get("refreshToken").asString(), 401);
    }

    @Test
    void logoutRevokesTheRefreshToken() throws Exception {
        JsonNode tokens = login(adminEmail, PASSWORD);
        String refreshToken = tokens.get("refreshToken").asString();

        mvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"" + refreshToken + "\"}"))
                .andExpect(status().isNoContent());

        refresh(refreshToken, 401);
    }

    @Test
    void refreshAfterLogoutDoesNotCloseTheOtherDevices() throws Exception {
        String laptop = login(adminEmail, PASSWORD).get("refreshToken").asString();
        String phone = login(adminEmail, PASSWORD).get("refreshToken").asString();

        mvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"" + laptop + "\"}"))
                .andExpect(status().isNoContent());
        refresh(laptop, 401);

        refresh(phone, 200);
    }

    @Test
    void switchTenantNeedsOnlyTheRefreshToken() throws Exception {
        UUID otherSalon = tenants.create(new CreateTenantRequest(
                        "Salone " + UUID.randomUUID(), Sector.HAIRDRESSER, Set.of(ModuleCode.AGENDA)))
                .id();
        users.addMemberToTenant(
                otherSalon, new CreateUserRequest(adminEmail, "Admin", PASSWORD, Set.of(SystemRole.OPERATOR)));
        String refreshToken = login(adminEmail, PASSWORD).get("refreshToken").asString();

        mvc.perform(post("/api/v1/auth/switch-tenant")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"" + refreshToken + "\", \"tenantId\": \"" + otherSalon + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.tenantId").value(otherSalon.toString()))
                .andExpect(jsonPath("$.user.roles[0]").value("OPERATOR"));
    }

    @Test
    void platformApisAreForTheSuperAdminOnly() throws Exception {
        JsonNode tokens = login(adminEmail, PASSWORD);

        mvc.perform(get("/api/v1/platform/tenants").header("Authorization", bearer(tokens)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/platform/tenants")).andExpect(status().isUnauthorized());

        String superAdmin = "root-" + UUID.randomUUID() + "@test.it";
        assertThat(users.createSuperAdminIfMissing(superAdmin, PASSWORD, "Root"))
                .isTrue();
        JsonNode rootTokens = login(superAdmin, PASSWORD);
        assertThat(rootTokens.at("/user/superAdmin").asBoolean()).isTrue();
        mvc.perform(get("/api/v1/platform/tenants").header("Authorization", bearer(rootTokens)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/users")
                        .header("Authorization", bearer(rootTokens))
                        .header(TenantFilter.HEADER, salon))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    private JsonNode login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode refresh(String refreshToken, int expectedStatus) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"" + refreshToken + "\"}"))
                .andExpect(status().is(expectedStatus))
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString());
    }

    private static String credentials(String email, String password) {
        return "{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}";
    }

    private static String bearer(JsonNode tokens) {
        return "Bearer " + tokens.get("accessToken").asString();
    }
}
