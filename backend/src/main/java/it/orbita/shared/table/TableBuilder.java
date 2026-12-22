package it.orbita.shared.table;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

/** Costruisce un {@link DataTable} scrivendo ogni valore nel formato della sua colonna. */
public final class TableBuilder {

    private final String title;
    private final String subtitle;
    private final List<TableColumn> columns = new ArrayList<>();
    private final List<List<@Nullable String>> rows = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();
    private List<@Nullable String> totals = List.of();

    public TableBuilder(String title, String subtitle) {
        this.title = title;
        this.subtitle = subtitle;
    }

    public TableBuilder text(String label) {
        return column(label, ColumnKind.TEXT);
    }

    public TableBuilder integer(String label) {
        return column(label, ColumnKind.INTEGER);
    }

    public TableBuilder hours(String label) {
        return column(label, ColumnKind.HOURS);
    }

    public TableBuilder money(String label) {
        return column(label, ColumnKind.MONEY);
    }

    public TableBuilder percent(String label) {
        return column(label, ColumnKind.PERCENT);
    }

    public TableBuilder date(String label) {
        return column(label, ColumnKind.DATE);
    }

    private TableBuilder column(String label, ColumnKind kind) {
        columns.add(new TableColumn(label, kind));
        return this;
    }

    public void row(@Nullable Object... values) {
        rows.add(cells(values));
    }

    public void totals(@Nullable Object... values) {
        totals = cells(values);
    }

    public void note(String note) {
        notes.add(note);
    }

    private List<@Nullable String> cells(@Nullable Object... values) {
        if (values.length != columns.size()) {
            throw new IllegalArgumentException(title + ": " + values.length + " valori per " + columns.size());
        }
        List<@Nullable String> cells = new ArrayList<>();
        for (Object value : values) {
            cells.add(
                    value instanceof BigDecimal number
                            ? number.toPlainString()
                            : value == null ? null : value.toString());
        }
        return cells;
    }

    public DataTable build() {
        return new DataTable(title, subtitle, columns, rows, totals, notes);
    }
}
