package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Quanto versare a un fondo pensione per un periodo, dai mesi chiusi.
 *
 * @param openMonths mesi del periodo ancora da chiudere: finche' ce ne sono la distinta non e' definitiva
 * @param official falso se almeno un mese e' di prova
 * @param dueOn entro quando versare
 * @param reference causale del bonifico
 * @param sentTotal totale di quando la distinta e' stata mandata
 */
public record PensionReportResponse(
        UUID fundId,
        String fundName,
        LocalDate from,
        String label,
        int members,
        BigDecimal employee,
        BigDecimal company,
        BigDecimal severance,
        BigDecimal total,
        int openMonths,
        boolean official,
        LocalDate dueOn,
        @Nullable String iban,
        @Nullable String reference,
        @Nullable LocalDate sentOn,
        @Nullable String sentBy,
        @Nullable BigDecimal sentTotal) {}
