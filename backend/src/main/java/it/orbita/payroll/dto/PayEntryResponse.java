package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Voce di paga di un mese. */
public record PayEntryResponse(
        UUID id,
        UUID itemId,
        String itemName,
        @Nullable String note,
        @Nullable BigDecimal quantity,
        @Nullable BigDecimal amount) {}
