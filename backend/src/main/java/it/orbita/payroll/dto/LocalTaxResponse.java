package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import it.orbita.payroll.model.LocalTaxKind;

/** Addizionale di una regione o di un comune. */
public record LocalTaxResponse(
        UUID id, LocalTaxKind kind, String name, int incomeYear, BigDecimal exemptIncome, List<BracketDto> brackets) {}
