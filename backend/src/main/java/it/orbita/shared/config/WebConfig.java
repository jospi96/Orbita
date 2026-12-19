package it.orbita.shared.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import it.orbita.shared.tenancy.TenantFilter;

/** Filtri HTTP dell'applicazione. */
@Configuration(proxyBeanMethods = false)
public class WebConfig {

    /** Il tenant va risolto prima di qualunque altro filtro che possa accedere ai dati. */
    @Bean
    FilterRegistrationBean<TenantFilter> tenantFilter() {
        FilterRegistrationBean<TenantFilter> registration = new FilterRegistrationBean<>(new TenantFilter());
        registration.addUrlPatterns("/api/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }
}
