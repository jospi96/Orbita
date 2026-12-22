package it.orbita.payroll.util;

import java.util.List;

import it.orbita.payroll.dto.SlipResponse;
import it.orbita.workforce.dto.AttendanceDay;

/**
 * Cedolino completo di quello che serve a non doverlo piu' ricalcolare.
 *
 * @param position quanto aggiunge ai conti dell'anno
 * @param days presenze del mese, per il Libro unico; vuote per le mensilita' aggiuntive
 */
public record SlipSnapshot(SlipResponse slip, YearPosition position, List<AttendanceDay> days) {}
