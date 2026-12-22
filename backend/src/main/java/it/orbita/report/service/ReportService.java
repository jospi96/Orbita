package it.orbita.report.service;

import it.orbita.report.dto.ReportQuery;
import it.orbita.report.model.ReportType;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.table.TableFormat;

/** Report dell'azienda corrente. */
public interface ReportService {

    DataTable table(ReportType type, ReportQuery query);

    /** Lo stesso report come file. */
    TableFile export(ReportType type, ReportQuery query, TableFormat format);
}
