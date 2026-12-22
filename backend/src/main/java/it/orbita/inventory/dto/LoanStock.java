package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Un articolo da dare in uso a una persona.
 *
 * @param free pezzi liberi in tutti i magazzini attivi; nullo se la giacenza non e' seguita
 * @param cost costo medio, o prezzo del fornitore se non e' mai stato caricato
 */
public record LoanStock(
        UUID variantId,
        String code,
        String name,
        boolean physical,
        boolean active,
        boolean trackSerials,
        @Nullable Integer free,
        @Nullable BigDecimal cost) {}
