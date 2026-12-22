package it.orbita.shared.table;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.dhatim.fastexcel.StyleSetter;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.jspecify.annotations.Nullable;

import it.orbita.shared.util.Csv;

/** Scrive una tabella come file. */
public final class TableWriter {

    private static final int MAX_WIDTH = 60;

    private TableWriter() {}

    public static byte[] write(DataTable table, TableFormat format) {
        return switch (format) {
            case CSV -> csv(table);
            case XLSX -> xlsx(table);
        };
    }

    /** Solo la tabella, con i totali in fondo: titolo e note darebbero fastidio a chi la importa. */
    public static byte[] csv(DataTable table) {
        StringBuilder csv = new StringBuilder(Csv.BOM);
        Csv.row(csv, table.columns().stream().map(TableColumn::label).toArray(String[]::new));
        table.rows().forEach(row -> csvRow(csv, table, row));
        if (!table.totals().isEmpty()) {
            csvRow(csv, table, table.totals());
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void csvRow(StringBuilder csv, DataTable table, List<@Nullable String> row) {
        @Nullable String[] cells = new String[row.size()];
        for (int i = 0; i < cells.length; i++) {
            ColumnKind kind = table.columns().get(i).kind();
            String value = row.get(i);
            boolean decimal = kind == ColumnKind.HOURS || kind == ColumnKind.MONEY || kind == ColumnKind.PERCENT;
            cells[i] = value != null && decimal ? value.replace('.', ',') : value;
        }
        Csv.row(csv, cells);
    }

    /** Titolo, periodo, tabella con numeri e date veri, totali e note. */
    public static byte[] xlsx(DataTable table) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (Workbook workbook = new Workbook(out, "Orbita", "1.0")) {
            Worksheet sheet = workbook.newWorksheet(table.title());
            sheet.value(0, 0, table.title());
            sheet.style(0, 0).bold().fontSize(14).set();
            sheet.value(1, 0, table.subtitle());
            int line = 3;
            for (int c = 0; c < table.columns().size(); c++) {
                sheet.value(line, c, table.columns().get(c).label());
                sheet.style(line, c).bold().set();
                sheet.width(c, width(table, c));
            }
            line++;
            sheet.freezePane(0, line);
            for (List<@Nullable String> row : table.rows()) {
                excelRow(sheet, line++, table, row, false);
            }
            if (!table.totals().isEmpty()) {
                excelRow(sheet, line++, table, table.totals(), true);
            }
            line++;
            for (String note : table.notes()) {
                sheet.value(line++, 0, note);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    private static void excelRow(Worksheet sheet, int line, DataTable table, List<@Nullable String> row, boolean bold) {
        for (int c = 0; c < row.size(); c++) {
            String value = row.get(c);
            if (value == null) {
                continue;
            }
            ColumnKind kind = table.columns().get(c).kind();
            switch (kind) {
                case TEXT -> sheet.value(line, c, value);
                case DATE -> sheet.value(line, c, LocalDate.parse(value));
                default -> sheet.value(line, c, new BigDecimal(value));
            }
            StyleSetter style = sheet.style(line, c);
            String format = format(kind);
            if (format != null) {
                style.format(format);
            }
            if (bold) {
                style.bold();
            }
            style.set();
        }
    }

    private static @Nullable String format(ColumnKind kind) {
        return switch (kind) {
            case TEXT, INTEGER -> null;
            case HOURS -> "0.00";
            case MONEY -> "#,##0.00";
            case PERCENT -> "0.0\"%\"";
            case DATE -> "dd/mm/yyyy";
        };
    }

    private static double width(DataTable table, int column) {
        int longest = table.columns().get(column).label().length();
        for (List<@Nullable String> row : table.rows()) {
            String value = row.get(column);
            longest = Math.max(longest, value == null ? 0 : value.length());
        }
        return Math.min(longest, MAX_WIDTH) + 3.0;
    }
}
