package it.orbita.report.dto;

import java.util.List;

import org.jspecify.annotations.Nullable;

import it.orbita.report.model.ReportType;

/**
 * Report pronto da mostrare o esportare. I valori sono testi: numeri con il punto decimale e date
 * {@code yyyy-MM-dd}, secondo il tipo della colonna; nullo = dato non disponibile.
 *
 * @param subtitle periodo o data a cui si riferisce
 * @param totals una cella per colonna, vuota se il report non ha totali
 * @param notes avvertenze per leggere i numeri
 */
public record ReportTable(
        ReportType type,
        String title,
        String subtitle,
        List<ReportColumn> columns,
        List<List<@Nullable String>> rows,
        List<@Nullable String> totals,
        List<String> notes) {}
