package it.orbita.billing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Documento appena emesso; importi in euro. */
public record IssuedDocument(UUID id, String number, LocalDate issueDate, BigDecimal taxable, BigDecimal total) {}
