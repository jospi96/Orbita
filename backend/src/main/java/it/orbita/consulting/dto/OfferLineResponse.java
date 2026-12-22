package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.WorkUnit;

/** Riga di un'offerta con il suo totale. */
public record OfferLineResponse(
        @Nullable UUID employeeId,
        @Nullable String employeeName,
        String description,
        WorkUnit unit,
        BigDecimal rate,
        BigDecimal quantity,
        BigDecimal total) {}
