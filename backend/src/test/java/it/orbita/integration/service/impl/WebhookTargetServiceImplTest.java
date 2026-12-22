package it.orbita.integration.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import it.orbita.shared.exception.BusinessRuleException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Un webhook non deve poter raggiungere la rete interna. */
class WebhookTargetServiceImplTest {

    private final WebhookTargetServiceImpl targets = new WebhookTargetServiceImpl(false);

    @ParameterizedTest
    @ValueSource(
            strings = {
                "http://93.184.216.34/",
                "ftp://93.184.216.34/",
                "https://127.0.0.1/",
                "https://10.1.2.3/",
                "https://192.168.1.10/",
                "https://172.20.0.1/",
                "https://169.254.169.254/latest/meta-data",
                "https://100.64.0.1/",
                "https://0.0.0.0/",
                "https://[::1]/",
                "https://[fd00::1]/",
                "https://[::ffff:10.0.0.1]/",
                "https://utente:password@93.184.216.34/",
                "https:///senza-host",
                "non un indirizzo",
            })
    void refuses(String url) {
        assertThatThrownBy(() -> targets.require(url)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void acceptsAPublicServer() {
        assertThat(targets.require(" https://93.184.216.34:8443/orbita ").getPort())
                .isEqualTo(8443);
    }
}
