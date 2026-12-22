package it.orbita.payroll.dto;

import java.time.Instant;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.model.MonthState;

/**
 * Stato dei cedolini di un mese.
 *
 * @param official vero se i cedolini hanno, o avranno alla chiusura, valore ufficiale
 * @param blocked perche' il mese aperto non si puo' chiudere; nullo se si puo'
 * @param reopenable vero se la chiusura si puo' ancora annullare
 */
public record PayrollMonthResponse(
        LocalDate month,
        MonthState state,
        boolean official,
        @Nullable String blocked,
        boolean reopenable,
        @Nullable Instant closedAt,
        @Nullable String closedBy,
        @Nullable Instant publishedAt) {}
