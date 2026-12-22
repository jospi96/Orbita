package it.orbita.inventory.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Consegna di un pezzo a una persona.
 *
 * @param serialId il pezzo scelto; obbligatorio per gli articoli con numero di serie
 * @param holdId la prenotazione che la consegna consuma
 * @param note a chi va il pezzo, per lo storico dei movimenti
 */
public record LoanRequest(
        UUID variantId, @Nullable UUID serialId, @Nullable UUID holdId, String reference, String note) {}
