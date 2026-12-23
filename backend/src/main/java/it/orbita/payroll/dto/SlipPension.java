package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Versamenti al fondo pensione di un cedolino.
 *
 * @param since primo mese versato
 * @param base retribuzione su cui si calcolano le percentuali
 * @param employee trattenuto al dipendente
 * @param company a carico dell'azienda, in piu' della paga
 * @param severance TFR del mese che va al fondo
 */
public record SlipPension(
        UUID fundId,
        String fundName,
        LocalDate since,
        boolean automatic,
        BigDecimal base,
        BigDecimal employeePercent,
        BigDecimal employee,
        BigDecimal companyPercent,
        BigDecimal company,
        BigDecimal severance) {}
