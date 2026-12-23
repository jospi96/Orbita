package it.orbita.payroll.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import it.orbita.payroll.dto.PensionFundRequest;
import it.orbita.payroll.dto.PensionFundResponse;
import it.orbita.payroll.dto.PensionReportResponse;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.table.TableFormat;

/** Fondi pensione dell'azienda e comunicazioni di quanto si versa. */
public interface PensionService {

    List<PensionFundResponse> funds();

    /** Fondi di categoria gia' compilati, da copiare e correggere. */
    List<PensionFundRequest> templates();

    PensionFundResponse create(PensionFundRequest request);

    PensionFundResponse update(UUID id, PensionFundRequest request);

    void delete(UUID id);

    /** Distinte di un anno, un periodo per riga, dall'ultimo; solo i periodi con almeno un iscritto. */
    List<PensionReportResponse> reports(int year);

    TableFile export(UUID fundId, LocalDate from, TableFormat format);

    /** Segna la distinta come mandata al fondo oggi; serve che i mesi del periodo siano chiusi. */
    PensionReportResponse markSent(UUID fundId, LocalDate from);

    PensionReportResponse undoSent(UUID fundId, LocalDate from);
}
