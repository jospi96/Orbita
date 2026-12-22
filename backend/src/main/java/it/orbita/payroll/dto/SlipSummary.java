package it.orbita.payroll.dto;

import java.util.List;
import java.util.UUID;

import it.orbita.payroll.model.SlipKind;

/** Riga dell'elenco dei cedolini di un mese. */
public record SlipSummary(
        UUID employeeId,
        String employeeName,
        SlipKind kind,
        String agreementName,
        SlipTotals totals,
        List<String> warnings) {}
