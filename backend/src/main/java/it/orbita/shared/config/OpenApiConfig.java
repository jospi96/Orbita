package it.orbita.shared.config;

import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;

import it.orbita.shared.tenancy.TenantFilter;

/** Documentazione OpenAPI: {@code /v3/api-docs} e Swagger UI su {@code /swagger-ui.html}. */
@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

    @Bean
    OpenAPI orbitaOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Orbita API")
                        .version("v1")
                        .description("CRM modulare multi-tenant. Gli errori seguono RFC 9457 (Problem Details)."))
                .components(new Components());
    }

    /** Documenta l'header del tenant su ogni operazione (provvisorio fino all'autenticazione). */
    @Bean
    OperationCustomizer tenantHeaderCustomizer() {
        return (operation, handlerMethod) -> operation.addParametersItem(new HeaderParameter()
                .name(TenantFilter.HEADER)
                .description("Id del tenant (provvisorio: in fase 2 sara' ricavato dal token)")
                .required(false)
                .schema(new StringSchema().format("uuid")));
    }
}
