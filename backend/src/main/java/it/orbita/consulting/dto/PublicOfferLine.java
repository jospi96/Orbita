package it.orbita.consulting.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.WorkUnit;

/** Riga di un'offerta vista dal cliente. */
public record PublicOfferLine(
        @Nullable String employeeName,
        String description,
        WorkUnit unit,
        BigDecimal rate,
        BigDecimal quantity,
        BigDecimal total) {}
