package it.orbita.ecommerce;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import it.orbita.ecommerce.event.ShopMessageRequested;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.support.ShopScenario;
import it.orbita.tenant.service.TenantService;

import static it.orbita.support.ShopScenario.ADMIN;
import static it.orbita.support.ShopScenario.SHOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Account dei clienti: registrazione, accesso, Google, carrello unito, ordini e nuova password. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
@Import(CheckoutIntegrationTest.MovableClockConfig.class)
class ShopAccountIntegrationTest {

    private static final String ACCOUNT = SHOP + "/account";
    private static final String CLIENT_ID = "negozio.apps.googleusercontent.com";
    private static final Pattern LINK_TOKEN = Pattern.compile("token=([\\w-]+)");
    private static final RSAKey GOOGLE_KEY = rsaKey();
    private static final HttpServer GOOGLE = fakeGoogle();

    @DynamicPropertySource
    static void google(DynamicPropertyRegistry registry) {
        registry.add(
                "orbita.shop.google.jwks-uri",
                () -> "http://localhost:" + GOOGLE.getAddress().getPort() + "/certs");
    }

    @AfterAll
    static void stopGoogle() {
        GOOGLE.stop(0);
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JsonMapper json;

    @Autowired
    CheckoutIntegrationTest.MovableClock clock;

    @Autowired
    TenantService tenants;

    @Autowired
    WarehouseService warehouses;

    @Autowired
    StockService stock;

    @Autowired
    ApplicationEvents events;

    private ShopScenario shop;

    @BeforeEach
    void createShop() throws Exception {
        clock.advance(Duration.ofHours(1)); // riparte da zero anche il limite ai tentativi
        shop = ShopScenario.create(mvc, json, tenants).stocked(warehouses, stock, 20, List.of());
    }

    @Test
    void guestOrdersAppearOnlyAfterTheEmailIsVerified() throws Exception {
        shop.order("anna@example.com", 1, "PAYMENT_BANK_TRANSFER");
        JsonNode session = register("Anna@Example.com");
        String secret = session.get("token").asString();
        shop.order("altra@example.com", 2, "PAYMENT_BANK_TRANSFER", "", secret);
        orders(secret)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].number").value("W-00002"));

        String link = lastLink();
        shop.customer(post(ACCOUNT + "/verification/confirm"), "{\"token\":\"" + link + "\"}")
                .andExpect(status().isNoContent());
        orders(secret).andExpect(jsonPath("$", hasSize(2)));
        shop.customer(post(ACCOUNT + "/verification/confirm"), "{\"token\":\"" + link + "\"}")
                .andExpect(status().isUnprocessableContent());

        shop.customer(put(ACCOUNT).header("X-Shop-Account", secret), "{\"firstName\":\"Anna\",\"lastName\":\"Neri\"}")
                .andExpect(jsonPath("$.lastName").value("Neri"))
                .andExpect(jsonPath("$.emailVerified").value(true));
        shop.customer(post(ACCOUNT + "/logout").header("X-Shop-Account", secret), "")
                .andExpect(status().isNoContent());
        orders(secret)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("SHOP_ACCOUNT_REQUIRED"));
        shop.customer(post(ACCOUNT + "/register"), registration("anna@example.com", null))
                .andExpect(status().isConflict());
    }

    @Test
    void anAccountOfAnotherCompanyIsNotRecognised() throws Exception {
        String secret = register("anna@example.com").get("token").asString();
        ShopScenario other = ShopScenario.create(mvc, json, tenants);
        other.customer(get(ACCOUNT).header("X-Shop-Account", secret), "").andExpect(status().isUnauthorized());
        other.customer(post(ACCOUNT + "/login"), login("anna@example.com", "password-lunga", null))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginMergesTheGuestCartWithTheSavedOne() throws Exception {
        String saved = shop.cart(3);
        shop.customer(post(ACCOUNT + "/register"), registration("anna@example.com", saved))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cartToken").value(saved));
        String guest = shop.cart(1);
        shop.customer(post(ACCOUNT + "/login"), login("anna@example.com", "password-lunga", guest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartToken").value(guest));
        shop.customer(get(SHOP + "/carts/" + guest), "")
                .andExpect(jsonPath("$.lines[0].quantity").value(3));
        shop.customer(get(SHOP + "/carts/" + saved), "").andExpect(status().isNotFound());
        // Da un altro dispositivo, senza carrello, si ritrova quello dell'account.
        shop.customer(post(ACCOUNT + "/login"), login("anna@example.com", "password-lunga", null))
                .andExpect(jsonPath("$.cartToken").value(guest));
    }

    @Test
    void aForgottenPasswordIsChangedWithTheLinkAndClosesTheSessions() throws Exception {
        String secret = register("anna@example.com").get("token").asString();
        long before = events.stream(ShopMessageRequested.class).count();
        shop.customer(post(ACCOUNT + "/password-reset"), "{\"email\":\"nessuno@example.com\"}")
                .andExpect(status().isNoContent());
        assertThat(events.stream(ShopMessageRequested.class).count()).isEqualTo(before);
        shop.customer(post(ACCOUNT + "/password-reset"), "{\"email\":\"anna@example.com\"}")
                .andExpect(status().isNoContent());
        String body = "{\"token\":\"" + lastLink() + "\",\"password\":\"un'altra password\"}";
        shop.customer(post(ACCOUNT + "/password-reset/confirm"), body).andExpect(status().isNoContent());
        shop.customer(post(ACCOUNT + "/password-reset/confirm"), body).andExpect(status().isUnprocessableContent());
        orders(secret).andExpect(status().isUnauthorized());
        shop.customer(post(ACCOUNT + "/login"), login("anna@example.com", "un'altra password", null))
                .andExpect(status().isOk());
    }

    @Test
    void tooManyWrongPasswordsStopTheLogin() throws Exception {
        register("anna@example.com");
        for (int i = 0; i < 5; i++) {
            shop.customer(post(ACCOUNT + "/login"), login("anna@example.com", "sbagliata", null))
                    .andExpect(status().isUnauthorized());
        }
        shop.customer(post(ACCOUNT + "/login"), login("anna@example.com", "password-lunga", null))
                .andExpect(status().isTooManyRequests());
        clock.advance(Duration.ofMinutes(16));
        shop.customer(post(ACCOUNT + "/login"), login("anna@example.com", "password-lunga", null))
                .andExpect(status().isOk());
    }

    @Test
    void googleSignInCreatesOrLinksTheAccount() throws Exception {
        shop.customer(post(ACCOUNT + "/google"), credential("anna@example.com", CLIENT_ID, true))
                .andExpect(status().isUnprocessableContent());
        shop.staff(put(ADMIN + "/order-settings"), """
                        {"returnsEnabled":true,"returnDays":14,"refundShipping":true,"accountsEnabled":true,
                         "googleClientId":"%s","notifyEmail":true,"notifySms":false,"notifyWhatsapp":false}
                        """.formatted(CLIENT_ID)).andExpect(status().isOk());
        shop.customer(get(SHOP + "/storefront"), "")
                .andExpect(jsonPath("$.googleClientId").value(CLIENT_ID));

        // Qualcuno si e' registrato con l'email di Anna senza verificarla: Google la restituisce ad Anna.
        String squatter = register("anna@example.com").get("token").asString();
        shop.customer(post(ACCOUNT + "/google"), credential("anna@example.com", "altro-negozio", true))
                .andExpect(status().isUnauthorized());
        shop.customer(post(ACCOUNT + "/google"), credential("anna@example.com", CLIENT_ID, false))
                .andExpect(status().isUnauthorized());
        shop.customer(post(ACCOUNT + "/google"), credential("anna@example.com", CLIENT_ID, true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.emailVerified").value(true))
                .andExpect(jsonPath("$.account.hasPassword").value(false));
        orders(squatter).andExpect(status().isUnauthorized());

        shop.customer(post(ACCOUNT + "/google"), credential("luca@example.com", CLIENT_ID, true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.firstName").value("Nome"));
    }

    // --- supporto ------------------------------------------------------------------------------

    private JsonNode register(String email) throws Exception {
        return shop.read(shop.customer(post(ACCOUNT + "/register"), registration(email, null))
                .andExpect(status().isCreated()));
    }

    private ResultActions orders(String secret) throws Exception {
        return shop.customer(get(ACCOUNT + "/orders").header("X-Shop-Account", secret), "");
    }

    private String lastLink() {
        String body = events.stream(ShopMessageRequested.class)
                .filter(message -> message.subject().contains("Abbigliamento"))
                .reduce((first, last) -> last)
                .orElseThrow()
                .body();
        assertThat(body).contains("https://" + shop.domain + "/shop/account/");
        Matcher matcher = LINK_TOKEN.matcher(body);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private static String registration(String email, String cart) {
        return """
                {"email":"%s","firstName":"Anna","lastName":"Rossi","password":"password-lunga"%s}
                """.formatted(email, cart == null ? "" : ",\"cartToken\":\"" + cart + "\"");
    }

    private static String login(String email, String password, String cart) {
        return "{\"email\":\"%s\",\"password\":\"%s\"%s}"
                .formatted(email, password, cart == null ? "" : ",\"cartToken\":\"" + cart + "\"");
    }

    private String credential(String email, String audience, boolean verified) throws Exception {
        SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .keyID(GOOGLE_KEY.getKeyID())
                        .build(),
                new JWTClaimsSet.Builder()
                        .issuer("https://accounts.google.com")
                        .audience(audience)
                        .subject("google-" + email)
                        .claim("email", email)
                        .claim("email_verified", verified)
                        .claim("given_name", "Nome")
                        .claim("family_name", "Cognome")
                        .issueTime(Date.from(clock.instant()))
                        .expirationTime(Date.from(clock.instant().plusSeconds(3600)))
                        .build());
        token.sign(new RSASSASigner(GOOGLE_KEY));
        return "{\"credential\":\"" + token.serialize() + "\"}";
    }

    private static RSAKey rsaKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("k1").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer fakeGoogle() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/certs", exchange -> {
                byte[] body = new JWKSet(GOOGLE_KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
