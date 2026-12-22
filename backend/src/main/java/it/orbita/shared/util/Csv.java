package it.orbita.shared.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

/** CSV come lo apre Excel in italiano: separatore ";" e virgola decimale. */
public final class Csv {

    /** Fa riconoscere a Excel gli accenti. */
    public static final String BOM = "\uFEFF";

    private Csv() {}

    public static void row(StringBuilder csv, @Nullable String... values) {
        csv.append(Arrays.stream(values).map(Csv::cell).collect(Collectors.joining(";")))
                .append("\r\n");
    }

    public static String amount(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /** Un testo del cliente che comincia come una formula si neutralizza con un apostrofo. */
    private static String cell(@Nullable String value) {
        if (value == null) {
            return "";
        }
        String safe = value.matches("(?s)[=+@\\t\\r].*|-(?![\\d,]+$).*") ? "'" + value : value;
        return safe.matches("(?s).*[;\"\\r\\n].*") ? "\"" + safe.replace("\"", "\"\"") + "\"" : safe;
    }
}
