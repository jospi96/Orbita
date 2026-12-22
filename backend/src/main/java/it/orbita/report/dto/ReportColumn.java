package it.orbita.report.dto;

import it.orbita.report.model.ColumnKind;

public record ReportColumn(String label, ColumnKind kind) {}
