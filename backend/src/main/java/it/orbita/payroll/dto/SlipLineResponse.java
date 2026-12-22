package it.orbita.payroll.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.model.SlipSection;

/** Riga di un cedolino; gli importi che si tolgono sono negativi. */
public record SlipLineResponse(
        SlipSection section,
        String label,
        @Nullable BigDecimal quantity,
        @Nullable BigDecimal rate,
        BigDecimal amount) {}
