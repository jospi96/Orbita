package it.orbita.shared.config;

import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

import it.orbita.shared.tenancy.TenantFilter;

/** Documentazione OpenAPI: {@code /v3/api-docs} e Swagger UI su {@code /swagger-ui.html}. */
@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

    private static final String BEARER = "bearer";

    @Bean
    OpenAPI orbitaOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Orbita API")
                        .version("v1")
                        .description("CRM modulare multi-tenant. Gli errori seguono RFC 9457 (Problem Details)."))
                .components(new Components()
                        .addSecuritySchemes(
                                BEARER,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    /** Documenta l'header del tenant: serve alla prenotazione online e al super admin. */
    @Bean
    OperationCustomizer tenantHeaderCustomizer() {
        return (operation, handlerMethod) -> operation.addParametersItem(new HeaderParameter()
                .name(TenantFilter.HEADER)
                .description("Salone: obbligatorio per le chiamate anonime, scelto liberamente dal super admin,"
                        + " ignorato per lo staff (vale il salone del token)")
                .required(false)
                .schema(new StringSchema().format("uuid")));
    }
}
