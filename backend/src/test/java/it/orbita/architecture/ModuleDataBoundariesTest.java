package it.orbita.architecture;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinTable;
import jakarta.persistence.Table;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.test.context.ActiveProfiles;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import it.orbita.OrbitaApplication;
import it.orbita.support.JpaTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Confini dei dati tra moduli (ADR 0001): ogni tabella appartiene al modulo della sua entità e
 * nessuna foreign key punta a una tabella di un altro modulo. Così un modulo si può estrarre in un
 * servizio con il suo database senza toccare gli altri.
 */
@DataJpaTest
@ActiveProfiles("test")
@Import(JpaTestConfig.class)
class ModuleDataBoundariesTest {

    /** Tabelle di infrastruttura, non di un modulo. */
    private static final Set<String> INFRASTRUCTURE_TABLES = Set.of("flyway_schema_history", "event_publication");

    @Autowired
    DataSource dataSource;

    private Map<String, String> moduleByTable;

    @BeforeEach
    void mapTablesToModules() {
        ApplicationModules modules = ApplicationModules.of(OrbitaApplication.class);
        moduleByTable = new HashMap<>();
        new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages("it.orbita").stream()
                        .filter(type -> type.isAnnotatedWith(Entity.class))
                        .forEach(entity -> register(modules, entity));
    }

    @Test
    void everyTableBelongsToAModule() throws SQLException {
        assertThat(moduleTables())
                .as("tabelle senza un'entità che le colleghi a un modulo")
                .allSatisfy(table -> assertThat(moduleByTable).containsKey(table));
    }

    @Test
    void noForeignKeyCrossesModules() throws SQLException {
        List<String> violations = new ArrayList<>();
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            for (String table : moduleTables()) {
                try (ResultSet keys =
                        metaData.getImportedKeys(connection.getCatalog(), connection.getSchema(), table)) {
                    while (keys.next()) {
                        String referenced = keys.getString("PKTABLE_NAME").toLowerCase(Locale.ROOT);
                        String from = moduleByTable.get(table);
                        String to = moduleByTable.get(referenced);
                        if (!from.equals(to)) {
                            violations.add("%s (%s) -> %s (%s)".formatted(table, from, referenced, to));
                        }
                    }
                }
            }
        }
        assertThat(violations).as("foreign key tra moduli diversi").isEmpty();
    }

    private void register(ApplicationModules modules, JavaClass entity) {
        String module = modules.stream()
                .filter(candidate -> candidate.contains(entity.getName()))
                .map(owner -> owner.getIdentifier().toString())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Entità fuori da un modulo: " + entity.getName()));
        String table = entity.tryGetAnnotationOfType(Table.class)
                .map(Table::name)
                .filter(name -> !name.isBlank())
                .orElse(entity.getSimpleName());
        moduleByTable.put(table.toLowerCase(Locale.ROOT), module);
        for (JavaField field : entity.getFields()) {
            field.tryGetAnnotationOfType(JoinTable.class)
                    .ifPresent(join -> moduleByTable.put(join.name().toLowerCase(Locale.ROOT), module));
            field.tryGetAnnotationOfType(CollectionTable.class)
                    .ifPresent(collection -> moduleByTable.put(collection.name().toLowerCase(Locale.ROOT), module));
        }
    }

    private List<String> moduleTables() throws SQLException {
        List<String> tables = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
                ResultSet rs = connection
                        .getMetaData()
                        .getTables(connection.getCatalog(), connection.getSchema(), "%", new String[] {"TABLE"})) {
            while (rs.next()) {
                String table = rs.getString("TABLE_NAME").toLowerCase(Locale.ROOT);
                if (!INFRASTRUCTURE_TABLES.contains(table)) {
                    tables.add(table);
                }
            }
        }
        return tables;
    }
}
