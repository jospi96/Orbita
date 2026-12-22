package it.orbita.report.service;

import it.orbita.report.dto.DashboardResponse;
import it.orbita.report.dto.ReportQuery;

/** Numeri per la schermata delle statistiche. */
public interface DashboardService {

    /** @param query valgono solo le date */
    DashboardResponse dashboard(ReportQuery query);
}
