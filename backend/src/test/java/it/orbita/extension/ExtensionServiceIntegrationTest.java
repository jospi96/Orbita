package it.orbita.extension;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import it.orbita.extension.model.ExtensionType;
import it.orbita.extension.service.ExtensionService;
import it.orbita.extension.spi.ExtensionProvider;
import it.orbita.extension.spi.ExtensionSetting;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Registro delle estensioni con un provider di prova, come lo dichiarera' un modulo vero. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ExtensionServiceIntegrationTest.TestProviders.class)
class ExtensionServiceIntegrationTest {

    private static final String URL = "/api/v1/extensions/TEST_PAYMENT";

    @TestConfiguration(proxyBeanMethods = false)
    static class TestProviders {

        @Bean
        ExtensionProvider testPayment() {
            return new ExtensionProvider() {
                @Override
                public String code() {
                    return "TEST_PAYMENT";
                }

                @Override
                public ExtensionType type() {
                    return ExtensionType.PAYMENT;
                }

                @Override
                public String displayName() {
                    return "Pagamento di prova";
                }

                @Override
                public String description() {
                    return "Solo per i test";
                }

                @Override
                public List<ExtensionSetting> settings() {
                    return List.of(
                            ExtensionSetting.required("account", "Conto"),
                            ExtensionSetting.secret("apiKey", "Chiave API"));
                }
            };
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    TenantService tenants;

    @Autowired
    ExtensionService extensions;

    @Test
    void anExtensionIsEnabledOnlyWithItsSettingsAndNeverShowsItsSecrets() throws Exception {
        UUID shop = tenants.create(new CreateTenantRequest(
                        "Negozio " + UUID.randomUUID(), Sector.RETAIL, Set.of(ModuleCode.ECOMMERCE)))
                .id();
        RequestPostProcessor admin = TestTokens.staffOf(shop, "EXTENSIONS_MANAGE");

        mvc.perform(get("/api/v1/extensions").param("type", "PAYMENT").with(admin))
                .andExpect(status().isOk())
                // Accanto ai metodi di pagamento veri (bonifico, contrassegno...).
                .andExpect(jsonPath("$[?(@.code == 'TEST_PAYMENT')].enabled").value(contains(false)));

        mvc.perform(put(URL).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"settings\":{\"account\":\"IT00\"}}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EXTENSION_MISSING_SETTING"));

        mvc.perform(put(URL).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"settings\":{\"account\":\"IT00\",\"apiKey\":\"segreta\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.settings[1].value").doesNotExist())
                .andExpect(jsonPath("$.settings[1].configured").value(true));

        // Il segreto lasciato vuoto resta quello salvato.
        mvc.perform(put(URL).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"settings\":{\"account\":\"IT99\",\"apiKey\":\"\"}}"))
                .andExpect(status().isOk());
        Map<String, String> configuration = TenantContext.callAs(
                shop, () -> extensions.configuration("TEST_PAYMENT").orElseThrow());
        assertThat(configuration).containsEntry("account", "IT99").containsEntry("apiKey", "segreta");

        mvc.perform(put(URL).with(admin).contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
                .andExpect(jsonPath("$.enabled").value(false));
        assertThat(TenantContext.callAs(shop, () -> extensions.configuration("TEST_PAYMENT")))
                .isEmpty();
        mvc.perform(put("/api/v1/extensions/NOPE")
                        .with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true}"))
                .andExpect(status().isNotFound());
    }
}
