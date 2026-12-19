package it.orbita.shared.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiConfigTest {

    @Test
    void operationIdJoinsControllerAndMethod() {
        assertThat(OpenApiConfig.operationId("PlatformTenantController", "list"))
                .isEqualTo("platformTenantList");
        assertThat(OpenApiConfig.operationId("Health", "check")).isEqualTo("healthCheck");
        assertThat(OpenApiConfig.operationId("Controller", "list")).isEqualTo("list");
    }
}
