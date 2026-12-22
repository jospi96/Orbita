package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.ExpenseKind;

/** Spesa di una nota. @param receiptName nome del file della ricevuta, se c'e' */
public record ExpenseItemResponse(
        UUID id,
        LocalDate day,
        ExpenseKind kind,
        String description,
        BigDecimal amount,
        @Nullable BigDecimal km,
        boolean traceable,
        boolean rebillable,
        @Nullable String receiptName) {}
