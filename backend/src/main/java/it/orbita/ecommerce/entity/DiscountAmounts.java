package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.DiscountType;
import it.orbita.shared.exception.DomainValidationException;

/** Controlli comuni a codici e regole. */
final class DiscountAmounts {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private DiscountAmounts() {}

    static void check(@Nullable DiscountType type, @Nullable BigDecimal amount) {
        if (type == null || type == DiscountType.FREE_SHIPPING) {
            return;
        }
        if (amount == null || amount.signum() <= 0) {
            throw new DomainValidationException("Lo sconto deve essere maggiore di zero");
        }
        if (type == DiscountType.PERCENT && amount.compareTo(HUNDRED) > 0) {
            throw new DomainValidationException("La percentuale va da 1 a 100");
        }
    }

    static void checkWindow(@Nullable Instant startsAt, @Nullable Instant endsAt) {
        if (startsAt != null && endsAt != null && !startsAt.isBefore(endsAt)) {
            throw new DomainValidationException("La fine della validita' deve venire dopo l'inizio");
        }
    }
}
