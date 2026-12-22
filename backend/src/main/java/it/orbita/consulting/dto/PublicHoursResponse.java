package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.ConfirmationStatus;

/** Ore viste dal cliente, senza tariffe. */
public record PublicHoursResponse(
        String companyName,
        String clientName,
        String project,
        LocalDate month,
        String contactName,
        ConfirmationStatus status,
        @Nullable String answeredBy,
        @Nullable String note,
        List<HoursRow> rows,
        BigDecimal total) {

    public record HoursRow(LocalDate day, @Nullable String employeeName, String description, BigDecimal hours) {}
}
