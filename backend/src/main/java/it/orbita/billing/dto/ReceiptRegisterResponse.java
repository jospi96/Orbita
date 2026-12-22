package it.orbita.billing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Registro dei corrispettivi del periodo, un giorno per riga; {@code vat} sono i totali per aliquota. */
public record ReceiptRegisterResponse(
        LocalDate from, LocalDate to, BigDecimal total, List<VatSummaryResponse> vat, List<ReceiptDayResponse> days) {}
