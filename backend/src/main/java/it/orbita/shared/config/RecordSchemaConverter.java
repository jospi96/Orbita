package it.orbita.shared.config;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.media.Schema;

/**
 * Le risposte sono record: ogni campo c'e' sempre, a meno che sia marcato {@link Nullable}. Senza
 * questa regola springdoc segna tutti i campi come facoltativi e il client TypeScript generato
 * dovrebbe controllare {@code undefined} ovunque. Le richieste restano descritte dalle annotazioni
 * di validazione ({@code @NotNull}, {@code @NotBlank}...).
 */
@Component
class RecordSchemaConverter implements ModelConverter {

    private static final String BASE_PACKAGE = "it.orbita.";
    private static final String NULL_TYPE = "null";

    @Override
    public Schema<?> resolve(AnnotatedType type, ModelConverterContext context, Iterator<ModelConverter> chain) {
        if (!chain.hasNext()) {
            return null;
        }
        Schema<?> resolved = chain.next().resolve(type, context, chain);
        Class<?> raw = Json.mapper().constructType(type.getType()).getRawClass();
        if (resolved == null || !isResponseRecord(raw)) {
            return resolved;
        }
        Schema<?> model = resolved.get$ref() == null
                ? resolved
                : context.getDefinedModels()
                        .get(resolved.get$ref().substring(resolved.get$ref().lastIndexOf('/') + 1));
        if (model != null && model.getProperties() != null) {
            describe(raw, model);
        }
        return resolved;
    }

    private static boolean isResponseRecord(Class<?> raw) {
        return raw.isRecord()
                && raw.getName().startsWith(BASE_PACKAGE)
                && !raw.getSimpleName().endsWith("Request");
    }

    private static void describe(Class<?> record, Schema<?> model) {
        List<String> required = new ArrayList<>();
        for (RecordComponent component : record.getRecordComponents()) {
            Schema<?> property = model.getProperties().get(component.getName());
            if (property == null) {
                continue;
            }
            if (!component.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                required.add(component.getName());
            } else if (property.getTypes() != null) {
                // OpenAPI 3.1: il campo c'e' sempre ma puo' valere null.
                Set<String> types = new LinkedHashSet<>(property.getTypes());
                types.add(NULL_TYPE);
                property.setTypes(types);
                required.add(component.getName());
            }
        }
        model.setRequired(required);
    }
}
