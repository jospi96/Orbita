package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/**
 * Scatti di anzianita' di una persona in un giorno.
 *
 * @param steps scatti maturati
 * @param stepAmount importo mensile lordo di uno scatto
 * @param due importo mensile lordo di tutti gli scatti maturati
 * @param nextOn da quando si paga il prossimo; nullo se sono gia' tutti maturati
 */
public record SeniorityStatus(
        LocalDate since,
        int steps,
        int maxSteps,
        BigDecimal stepAmount,
        BigDecimal due,
        @Nullable LocalDate nextOn) {}
