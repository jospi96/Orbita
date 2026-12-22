package it.orbita.report.util;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import it.orbita.report.dto.ReportColumn;
import it.orbita.report.dto.ReportTable;
import it.orbita.report.model.ColumnKind;
import it.orbita.report.model.ReportType;

/** Costruisce un {@link ReportTable} scrivendo ogni valore nel formato della sua colonna. */
public final class TableBuilder {

    private final ReportType type;
    private final String subtitle;
    private final List<ReportColumn> columns = new ArrayList<>();
    private final List<List<@Nullable String>> rows = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();
    private List<@Nullable String> totals = List.of();

    public TableBuilder(ReportType type, String subtitle) {
        this.type = type;
        this.subtitle = subtitle;
    }

    public TableBuilder text(String label) {
        return column(label, ColumnKind.TEXT);
    }

    public TableBuilder integer(String label) {
        return column(label, ColumnKind.INTEGER);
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
        columns.add(new ReportColumn(label, kind));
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
            throw new IllegalArgumentException(type + ": " + values.length + " valori per " + columns.size());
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

    public ReportTable build() {
        return new ReportTable(type, type.title(), subtitle, columns, rows, totals, notes);
    }
}
