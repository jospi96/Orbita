package it.orbita.shared.config;

import java.io.IOException;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serve il frontend Angular compilato, quando l'immagine Docker lo copia in {@code classpath:/static}.
 * Un percorso che non e' un file (per esempio {@code /agenda} o {@code /shop/prodotto/1}) riceve
 * {@code index.html}, cosi' il router di Angular gestisce anche i link aperti direttamente. API,
 * actuator e documentazione OpenAPI restano fuori. Senza il frontend (sviluppo, test) non cambia nulla.
 */
@Configuration(proxyBeanMethods = false)
class FrontendWebConfig implements WebMvcConfigurer {

    private static final String STATIC = "classpath:/static/";
    private static final String INDEX = "static/index.html";

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations(STATIC)
                .resourceChain(true)
                .addResolver(new SpaFallbackResolver());
    }

    /** {@code true} per i percorsi del frontend, cioe' tutto tranne API, actuator e OpenAPI. */
    static boolean isFrontendPath(String path) {
        String normalized = path.startsWith("/") ? path.substring(1) : path;
        return !(normalized.equals("api")
                || normalized.startsWith("api/")
                || normalized.equals("actuator")
                || normalized.startsWith("actuator/")
                || normalized.startsWith("v3/api-docs")
                || normalized.startsWith("swagger-ui"));
    }

    private static final class SpaFallbackResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            Resource requested = location.createRelative(resourcePath);
            if (requested.exists() && requested.isReadable()) {
                return requested;
            }
            if (!isFrontendPath(resourcePath)) {
                return null;
            }
            Resource index = new ClassPathResource(INDEX);
            return index.exists() ? index : null;
        }
    }
}
