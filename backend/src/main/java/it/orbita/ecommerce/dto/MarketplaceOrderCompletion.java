package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Dati scritti dall'operatore su un ordine di un marketplace.
 *
 * @param lines tutte le righe, nell'ordine in cui sono; vuoto per non toccare gli importi. Dopo
 *     l'incasso non si possono piu' cambiare
 * @param shipping spedizione pagata dal cliente; conta solo con {@code lines}
 * @param invoice dati della fattura, se il cliente la vuole; dopo l'incasso si emette dalla fatturazione
 */
public record MarketplaceOrderCompletion(
        @Nullable @Size(max = 100) String firstName,
        @Nullable @Size(max = 100) String lastName,
        @Nullable @Email @Size(max = 200) String email,
        @Nullable @Size(max = 50) String phone,
        @Nullable @Valid AddressDto address,
        List<@Valid MarketplaceLineCompletion> lines,

        @Nullable @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal shipping,

        @Nullable @Valid InvoiceRequest invoice) {

    public MarketplaceOrderCompletion {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
