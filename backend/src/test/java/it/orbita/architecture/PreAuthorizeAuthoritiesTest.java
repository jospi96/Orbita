package it.orbita.architecture;

import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import it.orbita.identity.model.Permission;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Le authority scritte nei {@code @PreAuthorize} sono stringhe: un errore di battitura non darebbe
 * errori di compilazione ma bloccherebbe l'endpoint per tutti. Qui ogni nome deve essere un
 * {@link Permission} o il ruolo del super admin.
 */
class PreAuthorizeAuthoritiesTest {

    private static final Pattern AUTHORITY_CALL = Pattern.compile("has(?:Any)?Authority\\(([^)]*)\\)");
    private static final Pattern QUOTED = Pattern.compile("'([^']+)'");
    private static final Set<String> ROLES = Set.of("ROLE_SUPER_ADMIN");

    @Test
    void everyAuthorityInPreAuthorizeExists() {
        Set<String> known = Stream.of(Permission.values()).map(Permission::name).collect(Collectors.toSet());
        List<String> unknown = new ArrayList<>();
        for (String expression : expressions()) {
            Matcher call = AUTHORITY_CALL.matcher(expression);
            while (call.find()) {
                Matcher name = QUOTED.matcher(call.group(1));
                while (name.find()) {
                    if (!known.contains(name.group(1)) && !ROLES.contains(name.group(1))) {
                        unknown.add(name.group(1) + " in " + expression);
                    }
                }
            }
        }
        assertThat(unknown).isEmpty();
    }

    /** Un permesso proposto nei profili ma che nessun endpoint controlla darebbe una falsa sicurezza. */
    @Test
    void everyPermissionOfferedInProfilesIsChecked() {
        String all = String.join(" ", expressions());
        assertThat(Stream.of(Permission.values()).filter(Permission::assignable))
                .allSatisfy(permission -> assertThat(all).contains("'" + permission.name() + "'"));
        assertThat(Stream.of(Permission.values()).filter(permission -> !permission.assignable()))
                .as("ora sono controllati: toglierli da NOT_IN_USE")
                .allSatisfy(permission -> assertThat(all).doesNotContain("'" + permission.name() + "'"));
    }

    private static List<String> expressions() {
        List<String> expressions = new ArrayList<>();
        new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages("it.orbita").stream()
                        .map(JavaClass::reflect)
                        .forEach(type -> {
                            collect(type, expressions);
                            Stream.of(type.getDeclaredMethods()).forEach(method -> collect(method, expressions));
                        });
        assertThat(expressions).as("nessun @PreAuthorize trovato").isNotEmpty();
        return expressions;
    }

    private static void collect(AnnotatedElement element, List<String> expressions) {
        PreAuthorize annotation = element.getAnnotation(PreAuthorize.class);
        if (annotation != null) {
            expressions.add(annotation.value());
        }
    }
}
