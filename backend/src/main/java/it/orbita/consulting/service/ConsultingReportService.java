package it.orbita.consulting.service;

import it.orbita.consulting.dto.ConsultingReportQuery;
import it.orbita.consulting.model.ConsultingReportType;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.table.TableFormat;

/** Margini, ore fatturabili e consulenti liberi. */
public interface ConsultingReportService {

    /** Chi ha solo il suo gruppo vede le commesse e le persone di quello; i margini vogliono anche gli stipendi. */
    DataTable table(ConsultingReportType type, ConsultingReportQuery query);

    TableFile export(ConsultingReportType type, ConsultingReportQuery query, TableFormat format);
}
