package it.orbita.marketplace.channel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import tools.jackson.databind.JsonNode;

import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.shared.util.Strings;

/** Lettura prudente degli ordini dei canali: un campo che manca resta nullo, non diventa un valore inventato. */
final class OrderJson {

    private OrderJson() {}

    static @Nullable String text(JsonNode node) {
        return Strings.trimToNull(node.asString(""));
    }

    static @Nullable BigDecimal amount(JsonNode node) {
        String value = text(node);
        return value == null ? null : new BigDecimal(value);
    }

    static BigDecimal amountOrZero(JsonNode node) {
        return Objects.requireNonNullElse(amount(node), BigDecimal.ZERO);
    }

    static @Nullable Instant instant(JsonNode node) {
        String value = text(node);
        return value == null ? null : OffsetDateTime.parse(value).toInstant();
    }

    /** Prezzo di un pezzo; se non si divide al centesimo si arrotonda in su e la differenza diventa uno sconto. */
    static @Nullable BigDecimal unitPrice(@Nullable BigDecimal lineTotal, int quantity) {
        return lineTotal == null ? null : lineTotal.divide(BigDecimal.valueOf(quantity), 2, RoundingMode.CEILING);
    }

    /** Nullo se non si conosce nemmeno il paese; le altre parti mancanti sono vuote. */
    static @Nullable AddressDto address(
            JsonNode city, JsonNode postalCode, JsonNode province, JsonNode country, JsonNode... lines) {
        String code = country.asString("").strip().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z]{2}")) {
            return null;
        }
        String line = Arrays.stream(lines)
                .map(OrderJson::text)
                .filter(Objects::nonNull)
                .collect(Collectors.joining(", "));
        return new AddressDto(
                cut(line, 300),
                cut(postalCode.asString(""), 20),
                cut(city.asString(""), 100),
                text(province) == null ? null : cut(province.asString(), 50),
                code);
    }

    static @Nullable String firstOf(@Nullable String preferred, @Nullable String other) {
        return preferred == null ? other : preferred;
    }

    private static String cut(String text, int max) {
        String trimmed = text.strip();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }
}
