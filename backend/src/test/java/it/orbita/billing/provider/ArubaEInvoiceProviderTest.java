package it.orbita.billing.provider;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.json.JsonMapper;

import it.orbita.billing.model.SdiStatus;
import it.orbita.billing.spi.EInvoiceException;
import it.orbita.billing.spi.EInvoiceFile;
import it.orbita.billing.spi.SdiOutcome;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ArubaEInvoiceProviderTest {

    private static final Map<String, String> CONFIG = Map.of("username", "moda", "password", "segreta");
    private static final EInvoiceFile FILE = new EInvoiceFile("IT01879020517_00001.xml", "<x/>");

    private MockRestServiceServer server;
    private ArubaEInvoiceProvider aruba;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        aruba = new ArubaEInvoiceProvider(
                builder,
                JsonMapper.builder().build(),
                Clock.fixed(Instant.parse("2026-12-22T10:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void sendsTheFileInBase64AndReusesTheToken() {
        expectToken(ArubaEInvoiceProvider.DEMO_AUTH);
        expectUpload("{\"errorCode\":\"0000\",\"uploadFileName\":\"IT01879020517_a.xml.p7m\"}");
        expectUpload("{\"errorCode\":\"0000\",\"uploadFileName\":\"IT01879020517_b.xml.p7m\"}");

        assertThat(aruba.send(FILE, CONFIG)).isEqualTo("IT01879020517_a.xml.p7m");
        assertThat(aruba.send(FILE, CONFIG)).isEqualTo("IT01879020517_b.xml.p7m");
        server.verify();
    }

    @Test
    void tellsAWrongFileFromATemporaryProblem() {
        expectToken(ArubaEInvoiceProvider.DEMO_AUTH);
        expectUpload("{\"errorCode\":\"0092\",\"errorDescription\":\"CAP errato\"}");
        expectUpload("{\"errorCode\":\"0095\",\"errorDescription\":\"Servizio non disponibile\"}");

        assertThatThrownBy(() -> aruba.send(FILE, CONFIG))
                .hasMessageContaining("CAP errato")
                .isInstanceOfSatisfying(
                        EInvoiceException.class,
                        e -> assertThat(e.isFileRefused()).isTrue());
        assertThatThrownBy(() -> aruba.send(FILE, CONFIG))
                .isInstanceOfSatisfying(
                        EInvoiceException.class,
                        e -> assertThat(e.isFileRefused()).isFalse());
    }

    @Test
    void wrongCredentialsDoNotRefuseTheFile() {
        server.expect(requestTo(ArubaEInvoiceProvider.DEMO_AUTH + "/auth/signin"))
                .andRespond(withBadRequest());

        assertThatThrownBy(() -> aruba.send(FILE, CONFIG))
                .isInstanceOfSatisfying(
                        EInvoiceException.class,
                        e -> assertThat(e.isFileRefused()).isFalse());
    }

    @Test
    void readsTheOutcomeFromTheLiveEnvironment() {
        Map<String, String> live = Map.of("username", "moda", "password", "segreta", "mode", "live");
        expectToken(ArubaEInvoiceProvider.LIVE_AUTH);
        server.expect(requestTo(ArubaEInvoiceProvider.LIVE_API
                        + "/services/invoice/out/getByFilename?filename=IT01879020517_a.xml.p7m"))
                .andExpect(header("Authorization", "Bearer T1"))
                .andRespond(withSuccess(
                        "{\"errorCode\":\"0000\",\"invoices\":[{\"number\":\"1/2026\",\"status\":\"Consegnata\"}]}",
                        MediaType.APPLICATION_JSON));

        assertThat(aruba.outcome("IT01879020517_a.xml.p7m", live))
                .get()
                .extracting(SdiOutcome::status)
                .isEqualTo(SdiStatus.DELIVERED);
        server.verify();
    }

    @ParameterizedTest
    @CsvSource({"1,", "3,", "Inviata,", "2,REJECTED", "Scartata,REJECTED", "5,UNDELIVERED", "7,DELIVERED"})
    void mapsTheStatesOfAruba(String status, SdiStatus expected) {
        assertThat(ArubaEInvoiceProvider.outcome(status, "").map(SdiOutcome::status))
                .isEqualTo(Optional.ofNullable(expected));
    }

    private void expectToken(String auth) {
        server.expect(requestTo(auth + "/auth/signin"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("grant_type=password")))
                .andRespond(withSuccess("{\"access_token\":\"T1\",\"expires_in\":1800}", MediaType.APPLICATION_JSON));
    }

    private void expectUpload(String response) {
        server.expect(requestTo(ArubaEInvoiceProvider.DEMO_API + "/services/invoice/upload"))
                .andExpect(header("Authorization", "Bearer T1"))
                .andExpect(jsonPath("$.dataFile").value("PHgvPg=="))
                .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));
    }
}
