package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * Ore lavorate da una persona in un mese, come le conosce il modulo che le raccoglie.
 *
 * @param approved falso se qualcuno le deve ancora approvare: per le paghe non valgono ancora
 */
public record WorkedMonth(boolean approved, Map<LocalDate, BigDecimal> hours) {}
