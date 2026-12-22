package it.orbita.architecture;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.modulith.events.Externalized;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Contratto degli eventi tra moduli (ADR 0001). Ogni classe in un package {@code event} è un
 * record immutabile, dichiara il canale su cui verrà pubblicata con {@code @Externalized}, porta il
 * {@code tenantId}, contiene solo tipi di valore (niente entità) e sopravvive a un giro JSON: così
 * si può spostare su Kafka o RabbitMQ senza toccare chi la pubblica o la ascolta.
 */
class IntegrationEventContractTest {

    private static final JsonMapper JSON =
            JsonMapper.builder().findAndAddModules().build();

    private static final Map<Class<?>, Object> SAMPLES = Map.of(
            Instant.class,
            Instant.parse("2027-01-12T09:00:00Z"),
            LocalDate.class,
            LocalDate.of(2027, 1, 12),
            String.class,
            "valore",
            int.class,
            3,
            Integer.class,
            3,
            long.class,
            3L,
            BigDecimal.class,
            new BigDecimal("12.50"),
            boolean.class,
            true,
            Boolean.class,
            true);

    static Stream<Class<?>> events() {
        return new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages("it.orbita").stream()
                        .filter(type -> type.getPackageName().endsWith(".event"))
                        .filter(type -> !type.getSimpleName().equals("package-info"))
                        .map(JavaClass::reflect)
                        .map(type -> (Class<?>) type);
    }

    @ParameterizedTest
    @MethodSource("events")
    void isAnExternalizableRecordScopedToATenant(Class<?> event) {
        assertThat(event.isRecord()).as("%s deve essere un record", event).isTrue();
        assertThat(event.getAnnotation(Externalized.class))
                .as("%s deve dichiarare il canale con @Externalized", event)
                .isNotNull();
        assertThat(Stream.of(event.getRecordComponents()).map(RecordComponent::getName))
                .as("%s deve portare il tenant", event)
                .contains("tenantId");
    }

    @ParameterizedTest
    @MethodSource("events")
    void carriesOnlyValueTypes(Class<?> event) {
        for (RecordComponent component : event.getRecordComponents()) {
            assertThat(isValueType(component.getGenericType()))
                    .as(
                            "%s.%s: solo tipi java.* o enum di un package model",
                            event.getSimpleName(), component.getName())
                    .isTrue();
        }
    }

    @ParameterizedTest
    @MethodSource("events")
    void survivesAJsonRoundTrip(Class<?> event) throws ReflectiveOperationException {
        Object original = sample(event);

        Object copy = JSON.readValue(JSON.writeValueAsString(original), event);

        assertThat(copy).isEqualTo(original);
    }

    private static boolean isValueType(Type type) {
        if (type instanceof ParameterizedType parameterized) {
            return isValueType(parameterized.getRawType())
                    && Stream.of(parameterized.getActualTypeArguments())
                            .allMatch(IntegrationEventContractTest::isValueType);
        }
        Class<?> raw = (Class<?>) type;
        return raw.isPrimitive()
                || raw.getName().startsWith("java.")
                || (raw.isEnum() && raw.getPackageName().endsWith(".model"));
    }

    private static Object sample(Class<?> event) throws ReflectiveOperationException {
        RecordComponent[] components = event.getRecordComponents();
        Class<?>[] types = Stream.of(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
        Object[] values = Stream.of(components)
                .map(component -> sampleValue(component.getType(), component.getGenericType()))
                .toArray();
        return event.getDeclaredConstructor(types).newInstance(values);
    }

    private static Object sampleValue(Class<?> type, Type generic) {
        if (SAMPLES.containsKey(type)) {
            return SAMPLES.get(type);
        }
        if (type == UUID.class) {
            return UUID.randomUUID();
        }
        if (type.isEnum()) {
            return type.getEnumConstants()[0];
        }
        if (type == Set.class || type == List.class) {
            Type element = ((ParameterizedType) generic).getActualTypeArguments()[0];
            Object value = sampleValue((Class<?>) element, element);
            return type == Set.class ? Set.of(value) : List.of(value);
        }
        throw new IllegalArgumentException("Aggiungi un valore di esempio per " + type);
    }
}
