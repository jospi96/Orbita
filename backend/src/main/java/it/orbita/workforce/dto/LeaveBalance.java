package it.orbita.workforce.dto;

import java.math.BigDecimal;

/**
 * Saldo in ore di ferie o permessi.
 *
 * @param accrued saldo iniziale e ore maturate nei mesi conclusi
 * @param taken ore approvate, comprese quelle future
 * @param pending ore chieste e non ancora approvate
 * @param available maturate meno approvate
 * @param yearEnd quante ne resteranno al 31 dicembre, tolte anche quelle in attesa
 */
public record LeaveBalance(
        BigDecimal accrued, BigDecimal taken, BigDecimal pending, BigDecimal available, BigDecimal yearEnd) {}
