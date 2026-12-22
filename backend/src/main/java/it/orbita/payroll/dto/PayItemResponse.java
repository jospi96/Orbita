package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.util.UUID;

import it.orbita.payroll.model.PayItemKind;
import it.orbita.payroll.model.PayItemUnit;

/** Voce di paga. */
public record PayItemResponse(
        UUID id,
        String name,
        PayItemKind kind,
        PayItemUnit unit,
        BigDecimal hourlyPercent,
        boolean contributed,
        boolean taxed,
        boolean severance,
        boolean active) {}
