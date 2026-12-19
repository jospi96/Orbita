package db.migration;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Rimuove le foreign key tra tabelle di moduli diversi (ADR 0001).
 *
 * <p>Ogni modulo deve poter essere estratto con il suo database senza sbrogliare vincoli: i
 * riferimenti verso altri moduli restano colonne UUID e l'integrità è garantita dai service. Le
 * foreign key interne a un modulo restano. È una migrazione Java perché i nomi dei vincoli
 * generati automaticamente cambiano tra PostgreSQL e H2: li leggiamo dai metadati JDBC.
 *
 * <p>La mappa tabella-modulo è fotografata alla versione 4 dello schema, come ogni migrazione. Per
 * le tabelle nuove vale il controllo in {@code ModuleDataBoundariesTest}.
 */
public class V4__drop_cross_module_foreign_keys extends BaseJavaMigration {

    static final Map<String, String> MODULE_BY_TABLE = Map.ofEntries(
            Map.entry("tenant", "tenant"),
            Map.entry("tenant_module", "tenant"),
            Map.entry("location", "tenant"),
            Map.entry("opening_hours", "tenant"),
            Map.entry("user_account", "identity"),
            Map.entry("membership", "identity"),
            Map.entry("membership_role", "identity"),
            Map.entry("customer", "customer"),
            Map.entry("notification", "notification"),
            Map.entry("staff_category", "agenda"),
            Map.entry("skill", "agenda"),
            Map.entry("service_offering", "agenda"),
            Map.entry("service_phase", "agenda"),
            Map.entry("service_required_skill", "agenda"),
            Map.entry("operator", "agenda"),
            Map.entry("operator_location", "agenda"),
            Map.entry("operator_category", "agenda"),
            Map.entry("operator_skill", "agenda"),
            Map.entry("work_shift", "agenda"),
            Map.entry("absence", "agenda"),
            Map.entry("booking_rules", "agenda"),
            Map.entry("recurring_series", "agenda"),
            Map.entry("recurring_series_service", "agenda"),
            Map.entry("appointment", "agenda"),
            Map.entry("appointment_line", "agenda"),
            Map.entry("waiting_list_entry", "agenda"));

    @Override
    public void migrate(Context context) throws SQLException {
        Connection connection = context.getConnection();
        List<String> statements = new ArrayList<>();
        DatabaseMetaData metaData = connection.getMetaData();
        String schema = connection.getSchema();
        try (ResultSet tables = metaData.getTables(connection.getCatalog(), schema, "%", new String[] {"TABLE"})) {
            while (tables.next()) {
                String table = tables.getString("TABLE_NAME");
                collectCrossModuleKeys(metaData, connection.getCatalog(), schema, table, statements);
            }
        }
        try (Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.execute(sql);
            }
        }
    }

    private static void collectCrossModuleKeys(
            DatabaseMetaData metaData, String catalog, String schema, String table, List<String> statements)
            throws SQLException {
        String owner = MODULE_BY_TABLE.get(table.toLowerCase(Locale.ROOT));
        if (owner == null) {
            return;
        }
        List<String> dropped = new ArrayList<>();
        try (ResultSet keys = metaData.getImportedKeys(catalog, schema, table)) {
            while (keys.next()) {
                String referenced = keys.getString("PKTABLE_NAME").toLowerCase(Locale.ROOT);
                String constraint = keys.getString("FK_NAME");
                boolean crossModule = !Objects.equals(owner, MODULE_BY_TABLE.get(referenced));
                if (crossModule && !dropped.contains(constraint)) {
                    dropped.add(constraint);
                    statements.add("alter table " + table + " drop constraint " + quote(constraint));
                }
            }
        }
    }

    private static String quote(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }
}
