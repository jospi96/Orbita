package it.orbita.platform;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Impostazioni del super admin attraverso le API vere: aspetto, immagini, saloni, parametri, attività. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminSettingsIntegrationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    TenantService tenants;

    @Autowired
    JdbcTemplate jdbc;

    private UUID salon;

    @BeforeEach
    void createSalon() {
        salon = tenants.create(new CreateTenantRequest(
                        "Salone " + UUID.randomUUID(), Sector.HAIRDRESSER, Set.of(ModuleCode.AGENDA)))
                .id();
    }

    @Test
    void salonUsesThePlatformThemeUntilItGetsItsOwn() throws Exception {
        mvc.perform(get("/api/v1/appearance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.template").value("PROFESSIONALE"))
                .andExpect(jsonPath("$.tenantId").doesNotExist());
        mvc.perform(get("/api/v1/appearance").header(TenantFilter.HEADER, salon))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inherited").value(true))
                .andExpect(jsonPath("$.tenantActive").value(true));

        mvc.perform(put("/api/v1/admin/appearance/tenants/{id}", salon)
                        .with(TestTokens.superAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(theme("#be185d", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inherited").value(false))
                .andExpect(jsonPath("$.primaryColor").value("#BE185D"));
        mvc.perform(get("/api/v1/appearance").header(TenantFilter.HEADER, salon))
                .andExpect(jsonPath("$.primaryColor").value("#BE185D"));

        mvc.perform(delete("/api/v1/admin/appearance/tenants/{id}", salon).with(TestTokens.superAdmin()))
                .andExpect(jsonPath("$.inherited").value(true));
        mvc.perform(get("/api/v1/admin/activity")
                        .param("tenantId", salon.toString())
                        .with(TestTokens.superAdmin()))
                .andExpect(jsonPath("$[0].action").value("THEME_RESET"))
                .andExpect(jsonPath("$[1].action").value("THEME_CHANGED"));
    }

    @Test
    void colorsMustBeHexToReachTheCss() throws Exception {
        mvc.perform(put("/api/v1/admin/appearance/platform")
                        .with(TestTokens.superAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(theme("red;background:url(x)", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void imagesAreCheckedByContentAndServedWithTheirType() throws Exception {
        var logo = upload(new MockMultipartFile("file", "logo.png", "image/png", PNG), "LOGO");
        mvc.perform(get(logo.get("url").asString()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(content().bytes(PNG));

        mvc.perform(multipart("/api/v1/admin/appearance/media")
                        .file(new MockMultipartFile("file", "finto.png", "image/png", "<svg onload=x>".getBytes()))
                        .param("kind", "LOGO")
                        .with(TestTokens.superAdmin()))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("APPEARANCE_UNSUPPORTED_IMAGE"));

        String logoId = logo.get("id").asString();
        mvc.perform(put("/api/v1/admin/appearance/tenants/{id}", salon)
                        .with(TestTokens.superAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(theme("#4F46E5", logoId)))
                .andExpect(jsonPath("$.logoUrl").value("/api/v1/media/" + logoId));
        mvc.perform(put("/api/v1/admin/appearance/tenants/{id}", salon)
                        .with(TestTokens.superAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(theme("#4F46E5", null)
                                .replace("\"faviconId\":null", "\"faviconId\":\"" + logoId + "\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("APPEARANCE_WRONG_IMAGE_KIND"));
    }

    @Test
    void suspendedSalonIsClosedExceptForItsTheme() throws Exception {
        mvc.perform(post("/api/v1/platform/tenants/{id}/suspend", salon).with(TestTokens.superAdmin()))
                .andExpect(jsonPath("$.active").value(false));

        mvc.perform(get("/api/v1/locations").header(TenantFilter.HEADER, salon))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TENANT_SUSPENDED"));
        mvc.perform(get("/api/v1/appearance").header(TenantFilter.HEADER, salon))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenantActive").value(false));
        mvc.perform(get("/api/v1/locations").header(TenantFilter.HEADER, salon).with(TestTokens.superAdmin()))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/platform/tenants/{id}/activate", salon).with(TestTokens.superAdmin()))
                .andExpect(jsonPath("$.active").value(true));
        mvc.perform(get("/api/v1/locations").header(TenantFilter.HEADER, salon)).andExpect(status().isOk());
    }

    @Test
    void modulesSectorsAndGlobalSettingsAreForTheSuperAdmin() throws Exception {
        mvc.perform(get("/api/v1/admin/settings").with(TestTokens.staff("USERS_MANAGE")))
                .andExpect(status().isForbidden());
        // Altri test, con un orologio fisso nel futuro, riempiono lo stesso registro e coprirebbero la voce cercata.
        jdbc.update("delete from activity_entry");

        mvc.perform(put("/api/v1/platform/tenants/{id}/modules", salon)
                        .with(TestTokens.superAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"modules\":[\"AGENDA\",\"CASSA\"]}"))
                .andExpect(jsonPath("$.modules.length()").value(2));

        mvc.perform(get("/api/v1/admin/sectors").with(TestTokens.superAdmin()))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$[?(@.sector == 'HAIRDRESSER')].displayName").value("Parrucchiere"));

        mvc.perform(put("/api/v1/admin/settings")
                        .with(TestTokens.superAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"emailEnabled":true,"telegramEnabled":false,"whatsappEnabled":false,
                                 "rejectionWindowMinutes":60,"minBookingNoticeMinutes":120,
                                 "minCancellationNoticeHours":12,"reconfirmationDaysBefore":1}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejectionWindowMinutes").value(60));
        mvc.perform(get("/api/v1/admin/activity").with(TestTokens.superAdmin()))
                .andExpect(jsonPath("$[*].action", hasItem("SETTINGS_CHANGED")));

        // Ripristina i valori della migrazione per gli altri test.
        mvc.perform(put("/api/v1/admin/settings")
                        .with(TestTokens.superAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"emailEnabled":true,"telegramEnabled":true,"whatsappEnabled":false,
                                 "rejectionWindowMinutes":120,"minBookingNoticeMinutes":180,
                                 "minCancellationNoticeHours":24,"reconfirmationDaysBefore":2}
                                """))
                .andExpect(status().isOk());
    }

    private JsonNode upload(MockMultipartFile file, String kind) throws Exception {
        var result = mvc.perform(multipart("/api/v1/admin/appearance/media")
                        .file(file)
                        .param("kind", kind)
                        .param("tenantId", salon.toString())
                        .with(TestTokens.superAdmin()))
                .andExpect(status().isCreated())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString());
    }

    private static String theme(String primary, String logoId) {
        return """
                {"template":"CLASSICO","primaryColor":"%s","secondaryColor":"#0EA5E9",
                 "backgroundColor":"#F5F6FA","surfaceColor":"#FFFFFF","textColor":"#1F2937",
                 "fontFamily":"Inter","radiusPx":12,"logoId":%s,"faviconId":null,"coverId":null}
                """.formatted(primary, logoId == null ? "null" : "\"" + logoId + "\"");
    }

    @Test
    void theSuperAdminMustChooseACompanyBeforeWorkingOnItsData() throws Exception {
        mvc.perform(get("/api/v1/agenda/skills").with(TestTokens.superAdmin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TENANT_REQUIRED"));
        mvc.perform(get("/api/v1/agenda/skills")
                        .header(TenantFilter.HEADER, salon)
                        .with(TestTokens.superAdmin()))
                .andExpect(status().isOk());
    }
}
