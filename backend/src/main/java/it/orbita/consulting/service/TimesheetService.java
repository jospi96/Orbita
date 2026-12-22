package it.orbita.consulting.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import it.orbita.consulting.dto.TimesheetRequest;
import it.orbita.consulting.dto.TimesheetResponse;
import it.orbita.consulting.dto.TimesheetSummary;
import it.orbita.workforce.dto.DecisionRequest;

/** Ore dei consulenti, un mese alla volta. */
public interface TimesheetService {

    /** Il mese di chi ha fatto l'accesso, anche se non ha ancora scritto niente. */
    TimesheetResponse mine(LocalDate month);

    TimesheetResponse save(LocalDate month, TimesheetRequest request);

    /** Manda il mese al responsabile: da qui non si modifica piu'. */
    TimesheetResponse submit(LocalDate month);

    TimesheetResponse withdraw(LocalDate month);

    /** Mesi mandati da chi si puo' approvare: tutti quelli in attesa e gli altri dell'ultimo anno. */
    List<TimesheetSummary> team();

    TimesheetResponse get(UUID id);

    /** Approva, o rimanda indietro ore in attesa o gia' approvate. */
    TimesheetResponse decide(UUID id, DecisionRequest decision);
}
