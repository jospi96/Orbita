package it.orbita.integration.security;

import java.time.Clock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

import it.orbita.integration.model.ApiScope;
import it.orbita.integration.service.ApiKeyService;
import it.orbita.shared.exception.CommonErrorCode;
import it.orbita.shared.security.SecurityProperties;
import it.orbita.shared.web.ApiPaths;
import it.orbita.shared.web.ProblemWriter;

/**
 * Catena di sicurezza dell'API pubblica, separata da quella dello staff: qui valgono solo le chiavi
 * dell'azienda, e ogni percorso chiede il permesso scritto nella chiave.
 */
@Configuration(proxyBeanMethods = false)
class PublicApiSecurity {

    @Bean
    @Order(1)
    SecurityFilterChain publicApi(
            HttpSecurity http,
            ApiKeyService keys,
            ProblemWriter problems,
            Clock clock,
            SecurityProperties properties,
            @Value("${orbita.public-api.requests-per-minute:120}") int perMinute)
            throws Exception {
        if (properties.requireHttps()) {
            http.redirectToHttps(Customizer.withDefaults());
        }
        String products = ApiPaths.PUBLIC_API + "/products/**";
        String stock = ApiPaths.PUBLIC_API + "/stock/**";
        String orders = ApiPaths.PUBLIC_API + "/orders/**";
        http.securityMatcher(ApiPaths.PUBLIC_API + "/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(
                        new ApiKeyFilter(keys, problems, clock, perMinute), AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth.requestMatchers(HttpMethod.GET, products)
                        .hasAuthority(ApiScope.PRODUCTS_READ.authority())
                        .requestMatchers(HttpMethod.PATCH, ApiPaths.PUBLIC_API + "/variants/*")
                        .hasAuthority(ApiScope.PRODUCTS_WRITE.authority())
                        .requestMatchers(HttpMethod.GET, stock, ApiPaths.PUBLIC_API + "/warehouses")
                        .hasAuthority(ApiScope.STOCK_READ.authority())
                        .requestMatchers(HttpMethod.PUT, stock)
                        .hasAuthority(ApiScope.STOCK_WRITE.authority())
                        .requestMatchers(HttpMethod.GET, orders)
                        .hasAuthority(ApiScope.ORDERS_READ.authority())
                        .requestMatchers(HttpMethod.POST, orders)
                        .hasAuthority(ApiScope.ORDERS_WRITE.authority())
                        .anyRequest()
                        .denyAll())
                .exceptionHandling(errors -> errors.accessDeniedHandler((request, response, ex) -> problems.write(
                        response, CommonErrorCode.ACCESS_DENIED, "La chiave non ha il permesso per questa chiamata")));
        return http.build();
    }
}
