package it.orbita.consulting.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import it.orbita.shared.security.SecurityProperties;
import it.orbita.shared.web.ApiPaths;

/** Offerte e ore da confermare si aprono senza accesso: le protegge il link segreto. */
@Configuration(proxyBeanMethods = false)
class OfferSecurity {

    @Bean
    @Order(3)
    SecurityFilterChain offerLinks(HttpSecurity http, SecurityProperties properties) throws Exception {
        if (properties.requireHttps()) {
            http.redirectToHttps(Customizer.withDefaults());
        }
        http.securityMatcher(ApiPaths.PUBLIC_OFFERS + "/**", ApiPaths.PUBLIC_HOURS + "/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.requestMatchers(
                                HttpMethod.GET,
                                ApiPaths.PUBLIC_OFFERS + "/*",
                                ApiPaths.PUBLIC_OFFERS + "/*/pdf",
                                ApiPaths.PUBLIC_HOURS + "/*")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                ApiPaths.PUBLIC_OFFERS + "/*/answer",
                                ApiPaths.PUBLIC_HOURS + "/*/answer")
                        .permitAll()
                        .anyRequest()
                        .denyAll());
        return http.build();
    }
}
