package it.orbita.payroll.dto;

import java.util.List;
import java.util.UUID;

/** Riga dell'elenco dei cedolini di un mese. */
public record SlipSummary(
        UUID employeeId, String employeeName, String agreementName, SlipTotals totals, List<String> warnings) {}
