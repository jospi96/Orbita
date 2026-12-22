package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Persona con la paga base sotto il minimo del suo livello.
 *
 * @param from da quando vale il minimo: gia' passata, oppure la data del prossimo aumento
 * @param upcoming vero se oggi la paga va ancora bene
 */
public record PayAlertResponse(
        UUID employeeId,
        String employeeName,
        String agreementName,
        String level,
        BigDecimal basePay,
        BigDecimal minimum,
        LocalDate from,
        boolean upcoming) {}
