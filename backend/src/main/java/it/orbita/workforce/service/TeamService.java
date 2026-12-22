package it.orbita.workforce.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import it.orbita.workforce.dto.EmployeeSummary;
import it.orbita.workforce.dto.WorkDay;

/** Chi e' chi ha fatto l'accesso, chi dipende da lui e quando lavora. Serve anche agli altri moduli. */
public interface TeamService {

    /** La scheda collegata all'account; errore se manca, perche' senza non si sa di chi sono i dati. */
    EmployeeSummary me();

    /** Chi ha fatto l'accesso e le persone che dipendono da lui, anche indirettamente; vuoto senza scheda. */
    Set<UUID> group();

    /**
     * Persone di cui chi ha fatto l'accesso approva ore e assenze: il suo gruppo, o tutti se gestisce il
     * personale. Se stesso solo se non ha un responsabile e gestisce il personale.
     */
    Set<UUID> approvable();

    /** Calendario di una persona, estremi compresi. */
    List<WorkDay> calendar(UUID employeeId, LocalDate from, LocalDate to);

    /** Avvisa per email i responsabili di una persona. */
    void notifyApprovers(UUID employeeId, String subject, String text);

    /** Avvisa per email una persona. */
    void notify(UUID employeeId, String subject, String text);
}
