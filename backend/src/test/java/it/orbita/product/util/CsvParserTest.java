package it.orbita.product.util;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvParserTest {

    @Test
    void readsQuotedFieldsWithSeparatorsQuotesAndNewlines() {
        List<List<String>> rows =
                CsvParser.parse("\uFEFFa;b;c\r\n\"x;y\";\"di \"\"lui\"\"\";\"riga1\nriga2\"\r\n\r\n;;\n");

        assertThat(rows).containsExactly(List.of("a", "b", "c"), List.of("x;y", "di \"lui\"", "riga1\nriga2"));
    }

    @Test
    void detectsTheCommaSeparator() {
        assertThat(CsvParser.parse("a,b\n1,2")).containsExactly(List.of("a", "b"), List.of("1", "2"));
    }

    @Test
    void rejectsUnclosedQuotes() {
        assertThatThrownBy(() -> CsvParser.parse("a;b\n\"x;y")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void parsesItalianAndEnglishDecimals() {
        assertThat(Decimals.parse("12,50")).isEqualByComparingTo(new BigDecimal("12.50"));
        assertThat(Decimals.parse("1.234,50")).isEqualByComparingTo(new BigDecimal("1234.50"));
        assertThat(Decimals.parse("1,234.50")).isEqualByComparingTo(new BigDecimal("1234.50"));
        assertThatThrownBy(() -> Decimals.parse("dieci")).hasMessageContaining("Numero non valido");
    }
}
