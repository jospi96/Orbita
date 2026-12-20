package it.orbita.product.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Lettore CSV minimo (RFC 4180): campi tra virgolette con virgolette raddoppiate, a capo dentro le
 * virgolette, fine riga CRLF o LF. Il separatore (punto e virgola o virgola) si ricava
 * dall'intestazione, cosi' funzionano sia i file di Excel italiano sia quelli standard.
 */
public final class CsvParser {

    private static final char BOM = '\uFEFF';
    private static final char QUOTE = '"';

    private final String text;
    private final char separator;
    private final List<List<String>> rows = new ArrayList<>();
    private List<String> row = new ArrayList<>();
    private final StringBuilder field = new StringBuilder();
    private boolean quoted;
    private int position;

    private CsvParser(String text) {
        this.text = text;
        this.separator = detectSeparator(text);
    }

    /** Righe del file, senza le righe completamente vuote. La prima e' l'intestazione. */
    public static List<List<String>> parse(String content) {
        String text = !content.isEmpty() && content.charAt(0) == BOM ? content.substring(1) : content;
        return new CsvParser(text).read();
    }

    private List<List<String>> read() {
        for (position = 0; position < text.length(); position++) {
            char c = text.charAt(position);
            if (quoted) {
                readQuoted(c);
            } else {
                readPlain(c);
            }
        }
        if (quoted) {
            throw new IllegalArgumentException("Virgolette non chiuse nel file CSV");
        }
        if (field.length() > 0 || !row.isEmpty()) {
            endRow();
        }
        return rows;
    }

    private void readQuoted(char c) {
        if (c != QUOTE) {
            field.append(c);
        } else if (next() == QUOTE) {
            field.append(QUOTE);
            position++;
        } else {
            quoted = false;
        }
    }

    private void readPlain(char c) {
        if (c == QUOTE) {
            quoted = true;
        } else if (c == separator) {
            endField();
        } else if (c == '\n' || c == '\r') {
            if (c == '\r' && next() == '\n') {
                position++;
            }
            endRow();
        } else {
            field.append(c);
        }
    }

    private char next() {
        return position + 1 < text.length() ? text.charAt(position + 1) : 0;
    }

    private void endField() {
        row.add(field.toString());
        field.setLength(0);
    }

    private void endRow() {
        endField();
        if (row.stream().anyMatch(value -> !value.isBlank())) {
            rows.add(row);
        }
        row = new ArrayList<>();
    }

    private static char detectSeparator(String text) {
        int end = text.indexOf('\n');
        String header = end < 0 ? text : text.substring(0, end);
        long semicolons = header.chars().filter(c -> c == ';').count();
        long commas = header.chars().filter(c -> c == ',').count();
        return semicolons >= commas && semicolons > 0 ? ';' : ',';
    }
}
