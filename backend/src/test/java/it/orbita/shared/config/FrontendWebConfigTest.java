package it.orbita.shared.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FrontendWebConfigTest {

    @Test
    void frontendPathsExcludeApiActuatorAndOpenApi() {
        assertThat(FrontendWebConfig.isFrontendPath("/")).isTrue();
        assertThat(FrontendWebConfig.isFrontendPath("/agenda")).isTrue();
        assertThat(FrontendWebConfig.isFrontendPath("shop/prodotto/1")).isTrue();
        assertThat(FrontendWebConfig.isFrontendPath("/main-ABC.js")).isTrue();
        assertThat(FrontendWebConfig.isFrontendPath("/apicoltura")).isTrue();

        assertThat(FrontendWebConfig.isFrontendPath("/api/v1/locations")).isFalse();
        assertThat(FrontendWebConfig.isFrontendPath("api")).isFalse();
        assertThat(FrontendWebConfig.isFrontendPath("/actuator/health")).isFalse();
        assertThat(FrontendWebConfig.isFrontendPath("/v3/api-docs")).isFalse();
        assertThat(FrontendWebConfig.isFrontendPath("/swagger-ui/index.html")).isFalse();
    }
}
