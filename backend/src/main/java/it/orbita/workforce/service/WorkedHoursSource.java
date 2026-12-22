package it.orbita.workforce.service;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import it.orbita.workforce.dto.WorkedMonth;

/**
 * Chi raccoglie le ore lavorate giorno per giorno (per la consulenza, quelle sulle commesse). Gestione
 * personale non sa chi e': chi non ha ore da nessuna parte si considera presente come da calendario.
 */
public interface WorkedHoursSource {

    /** Ore del mese per persona; chi non ne ha scritte non compare. */
    Map<UUID, WorkedMonth> workedHours(LocalDate month);
}
