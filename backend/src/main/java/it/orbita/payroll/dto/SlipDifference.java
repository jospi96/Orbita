package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Differenza fra un cedolino chiuso e lo stesso ricalcolato con i dati di adesso.
 *
 * @param corrected lordo gia' aggiunto a un mese seguente per questa differenza
 * @param difference lordo ancora da correggere: positivo se spetta alla persona
 */
public record SlipDifference(
        UUID employeeId,
        String employeeName,
        BigDecimal closedGross,
        BigDecimal newGross,
        BigDecimal corrected,
        BigDecimal difference) {}
