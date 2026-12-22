package it.orbita.payroll.dto;

import java.math.BigDecimal;

import it.orbita.payroll.model.RuleUnit;

/** Valore di una regola, con il testo da mostrare. */
public record RuleAmount(String code, String label, RuleUnit unit, BigDecimal amount) {}
