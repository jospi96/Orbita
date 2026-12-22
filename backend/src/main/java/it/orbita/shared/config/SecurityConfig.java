package it.orbita.shared.config;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import it.orbita.shared.exception.CommonErrorCode;
import it.orbita.shared.security.OrbitaClaims;
import it.orbita.shared.security.SecurityProperties;
import it.orbita.shared.tenancy.DomainTenantResolver;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.shared.tenancy.TenantStatus;
import it.orbita.shared.web.ApiPaths;
import it.orbita.shared.web.ProblemWriter;

/**
 * Sicurezza delle API: token JWT firmati HMAC-SHA256, nessuna sessione HTTP, permessi controllati
 * con {@code @PreAuthorize} sui controller. Restano pubbliche solo le chiamate della prenotazione
 * online e il login.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfig {

    @Bean
    SecurityFilterChain apiSecurity(
            HttpSecurity http,
            ProblemWriter problems,
            ObjectProvider<TenantStatus> tenantStatus,
            ObjectProvider<DomainTenantResolver> domains,
            SecurityProperties properties)
            throws Exception {
        if (properties.requireHttps()) {
            // In produzione: le richieste HTTP vanno su HTTPS; HSTS e' attivo di base sulle risposte HTTPS.
            http.redirectToHttps(Customizer.withDefaults());
        }
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.requestMatchers(
                                HttpMethod.POST,
                                ApiPaths.AUTH + "/login",
                                ApiPaths.AUTH + "/refresh",
                                ApiPaths.AUTH + "/switch-tenant",
                                ApiPaths.AUTH + "/logout")
                        .permitAll()
                        // Prenotazione online: il cliente non ha un account (l'OTP arrivera' piu' avanti).
                        .requestMatchers(
                                HttpMethod.GET, ApiPaths.API_V1 + "/locations", ApiPaths.API_V1 + "/locations/*")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, ApiPaths.AGENDA + "/services", ApiPaths.AGENDA + "/booking/**")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                ApiPaths.API_V1 + "/customers/identify",
                                ApiPaths.AGENDA + "/appointments")
                        .permitAll()
                        // Tema e immagini servono anche alla pagina di login e alla prenotazione.
                        .requestMatchers(HttpMethod.GET, ApiPaths.APPEARANCE, ApiPaths.MEDIA + "/*")
                        .permitAll()
                        // Vetrina: catalogo e carrello si usano senza account (il carrello e' protetto dal suo token).
                        .requestMatchers(ApiPaths.SHOP + "/**")
                        .permitAll()
                        // Area cliente: ogni servizio controlla la sessione dell'account.
                        .requestMatchers(ApiPaths.CUSTOMER_AREA + "/**")
                        .permitAll()
                        .requestMatchers(ApiPaths.PLATFORM + "/**", ApiPaths.ADMIN + "/**")
                        .hasAuthority(OrbitaClaims.ROLE_SUPER_ADMIN)
                        .requestMatchers(ApiPaths.API_V1 + "/**")
                        .authenticated()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/actuator/health/**")
                        .permitAll()
                        // Frontend Angular servito dallo stesso jar (immagine Docker): pagine e file statici.
                        .requestMatchers(request -> HttpMethod.GET.matches(request.getMethod())
                                && FrontendWebConfig.isFrontendPath(request.getRequestURI()))
                        .permitAll()
                        .anyRequest()
                        .hasAuthority(OrbitaClaims.ROLE_SUPER_ADMIN))
                .oauth2ResourceServer(oauth -> oauth.jwt(
                                jwt -> jwt.jwtAuthenticationConverter(authenticationConverter()))
                        .authenticationEntryPoint((request, response, ex) -> problems.write(
                                response, CommonErrorCode.AUTHENTICATION_REQUIRED, "Accesso richiesto o scaduto")))
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, ex) ->
                                problems.write(response, CommonErrorCode.AUTHENTICATION_REQUIRED, "Accesso richiesto"))
                        .accessDeniedHandler((request, response, ex) -> problems.write(
                                response, CommonErrorCode.ACCESS_DENIED, "Permesso mancante per questa operazione")))
                .addFilterAfter(
                        new TenantFilter(problems, tenantStatus, domains), BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecurityProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey(properties))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.jwt().issuer())));
        return decoder;
    }

    @Bean
    JwtEncoder jwtEncoder(SecurityProperties properties) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey(properties)));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /** Ruoli e permessi arrivano gia' pronti nel claim {@code authorities}. */
    private static JwtAuthenticationConverter authenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::authorities);
        return converter;
    }

    private static Collection<GrantedAuthority> authorities(Jwt jwt) {
        List<String> claimed = jwt.getClaimAsStringList(OrbitaClaims.AUTHORITIES);
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (claimed != null) {
            claimed.forEach(authority -> authorities.add(new SimpleGrantedAuthority(authority)));
        }
        if (Boolean.TRUE.equals(jwt.getClaimAsBoolean(OrbitaClaims.SUPER_ADMIN))) {
            authorities.add(new SimpleGrantedAuthority(OrbitaClaims.ROLE_SUPER_ADMIN));
        }
        return authorities;
    }

    private static SecretKey secretKey(SecurityProperties properties) {
        return new SecretKeySpec(properties.jwt().secretBytes(), "HmacSHA256");
    }
}
