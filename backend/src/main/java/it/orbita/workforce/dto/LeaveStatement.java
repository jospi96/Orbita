package it.orbita.workforce.dto;

import java.math.BigDecimal;

/**
 * Situazione di ferie o permessi a fine mese, in ore, come si scrive nel cedolino.
 *
 * @param previous residuo degli anni prima
 * @param accrued maturate da inizio anno
 * @param taken godute da inizio anno
 * @param left residuo a fine mese
 */
public record LeaveStatement(BigDecimal previous, BigDecimal accrued, BigDecimal taken, BigDecimal left) {}
