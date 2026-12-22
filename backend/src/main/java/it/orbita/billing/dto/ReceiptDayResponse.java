package it.orbita.billing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Corrispettivi di un giorno, al netto dei rimborsi. */
public record ReceiptDayResponse(LocalDate date, int operations, BigDecimal total, List<VatSummaryResponse> vat) {}
