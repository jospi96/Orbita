package it.orbita.report.service;

import it.orbita.report.dto.ReportFile;
import it.orbita.report.dto.ReportQuery;
import it.orbita.report.dto.ReportTable;
import it.orbita.report.model.ReportFormat;
import it.orbita.report.model.ReportType;

/** Report dell'azienda corrente. */
public interface ReportService {

    ReportTable table(ReportType type, ReportQuery query);

    /** Lo stesso report come file. */
    ReportFile export(ReportType type, ReportQuery query, ReportFormat format);
}
