package it.orbita.workforce.service;

import java.time.LocalDate;
import java.util.List;

import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.table.TableFormat;
import it.orbita.workforce.dto.Attendance;
import it.orbita.workforce.model.AttendanceView;

/** Presenze e assenze di un mese, per le paghe. */
public interface AttendanceService {

    /** Dipendenti con un contratto nel mese, in ordine di cognome. */
    List<Attendance> month(LocalDate month);

    DataTable table(LocalDate month, AttendanceView view);

    TableFile export(LocalDate month, AttendanceView view, TableFormat format);
}
