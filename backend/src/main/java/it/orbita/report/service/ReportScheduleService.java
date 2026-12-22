package it.orbita.report.service;

import java.util.List;
import java.util.UUID;

import it.orbita.report.dto.ReportScheduleRequest;
import it.orbita.report.dto.ReportScheduleResponse;

/** Invio periodico dei report via email. */
public interface ReportScheduleService {

    List<ReportScheduleResponse> list();

    ReportScheduleResponse create(ReportScheduleRequest request);

    ReportScheduleResponse update(UUID id, ReportScheduleRequest request);

    void delete(UUID id);

    /** Manda subito il report dell'ultimo periodo completo, senza spostare il prossimo invio. */
    ReportScheduleResponse sendNow(UUID id);

    /** Manda i report previsti per oggi, di tutte le aziende; restituisce quanti ne ha messi in coda. */
    int sendDue();
}
