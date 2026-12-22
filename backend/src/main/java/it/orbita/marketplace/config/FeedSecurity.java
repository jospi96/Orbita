package it.orbita.marketplace.config;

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

/** I cataloghi si leggono senza accesso: li protegge l'indirizzo segreto, che l'azienda puo' cambiare. */
@Configuration(proxyBeanMethods = false)
class FeedSecurity {

    @Bean
    @Order(2)
    SecurityFilterChain catalogFeeds(HttpSecurity http, SecurityProperties properties) throws Exception {
        if (properties.requireHttps()) {
            http.redirectToHttps(Customizer.withDefaults());
        }
        http.securityMatcher(ApiPaths.FEEDS + "/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.requestMatchers(HttpMethod.GET, ApiPaths.FEEDS + "/*")
                        .permitAll()
                        .anyRequest()
                        .denyAll());
        return http.build();
    }
}
